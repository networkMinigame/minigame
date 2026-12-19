# v2 서버 스레드 구조

> 서버의 스레드·큐 배치와 공유 상태 규칙을 정리한다. 이름의 뜻은 [이름 표](README.md#이름)를 따른다. 메시지 종류와 필드는 `networkgame.protocol`의 `ClientMsg`·`ServerMsg`가, 진행 단계별로 받는 요청은 `GamePhase`가 기준이라 여기에 다시 적지 않는다.

## 배치

![v2 서버 배치도](server.svg)

- 접속 하나마다 Session이 생기고, Session은 Reader와 Writer 스레드를 하나씩 띄운다.
- Reader가 받은 메시지와 연결 종료는 모두 receiveQueue 하나로 모이고, DispatcherLoop만 이 큐를 꺼낸다.
- DispatcherLoop가 만든 응답은 SessionManager를 거쳐 받을 사람의 sendQueue에 들어가고, 그 세션의 Writer가 소켓에 쓴다.

## 스레드별 역할

스레드 수는 2 + 2 × 접속 수다.

| 스레드 | 개수 | 하는 일 | 만질 수 있는 것 |
|---|---|---|---|
| **Acceptor** | 1 | `ServerMain`의 main 스레드가 `Server.start()`에서 `accept()`를 반복한다. 받은 소켓에 `setTcpNoDelay(true)`를 켜고 Session을 만든 뒤 `Session.start()`로 등록과 스레드 시작을 맡긴다 | 서버 소켓, SessionManager 등록 |
| **Reader** | 접속당 1 | 한 줄을 읽어 `ClientMsg`로 바꾸고 세션 ID와 함께 receiveQueue에 넣는다. 읽기가 끝나면 마지막으로 LEAVE를 넣는다. 해석에 실패한 줄은 WARN을 남기고 건너뛴다 | 자기 소켓 입력, receiveQueue (넣기만) |
| **DispatcherLoop** | 1 | receiveQueue의 이벤트를 순서대로 꺼내고 각 처리 결과를 즉시 전달한다. 한 주기를 마치면 33ms 기다린다 | Lobby, Heartbeat, GameManager, MatchRunner, SessionManager |
| **Writer** | 접속당 1 | 자기 sendQueue에서 `take()`로 꺼내 JSON 한 줄로 쓴다. REJECT를 보낸 뒤에는 스스로 끝나며 연결을 닫는다 | 자기 소켓 출력 |

## 지켜야 할 것

- **소켓에 쓰는 건 Writer뿐이다.** 다른 스레드가 직접 쓰면 두 메시지가 한 줄에 섞인다. DispatcherLoop가 `SessionManager.deliver`를 호출하면 Send와 Reject는 각 세션의 sendQueue에 들어가고 Close는 연결을 닫는다.
- **게임 상태는 DispatcherLoop 스레드만 바꾼다.** Lobby는 입장자·거절한 세션과 준비 상태를, Heartbeat는 PING과 응답 시각을 관리한다. GameManager는 진행 단계·로딩 회차와 현재 경기를, MatchRunner는 경기 갱신과 상태 전송 시각을 관리한다. 이 객체들은 모두 같은 스레드에서 동작한다.
- **수신자는 판단할 때 정한다.** MatchRunner는 Lobby에서 입장 순서가 보존되는 읽기 전용 명단을 받는다. 각 처리가 끝날 때마다 DispatcherLoop가 반환된 Outbound를 순서대로 전달한다. Send는 세션 ID 목록을 복사하므로 같은 tick에 뒤늦게 입장한 사람에게 앞선 LEFT가 가지 않는다.
- **경기 진행**은 MatchRunner가 PLAYING에서만 맡는다. START 시각부터 직전 입력으로 경과 시간을 계산한 뒤 새 방향 입력을 세션에 해당하는 playerId로 전달한다. 경기 중 로비 좌표 MOVE는 무시한다. MiniGame 구현체가 START 직후와 이동 상태 뒤에 보낼 추가 메시지, 로딩 중과 경기 중의 퇴장 처리를 정한다.
- **경기 이동 상태 전송:** PLAYING에 진입한 첫 주기를 기준으로 33ms마다 GameManager.playingGame()이 반환한 MiniGame의 이동 상태를 조회해 JOIN 참가자에게 보낸다. 퇴장·응답 시간 초과를 먼저 처리하고 상태 목록에서도 퇴장자를 제외한다. 긴 주기 지연에도 밀린 전송을 몰아서 보내지 않는다. GAME_MOVE_STATE를 받은 뒤의 화면 갱신은 [클라이언트 구조](../../client-structure.md)를 따른다.
- **스레드끼리 공유하는 데이터는 세 곳이다.** 종료 플래그(`Server.closing`, `Session.closed`)는 [서버 전체 종료](#서버-전체-종료)와 [연결 닫기](#연결-닫기)에서 다룬다.

  | 공유 대상 | 타입 | 넣는 쪽 | 꺼내거나 읽는 쪽 |
  |---|---|---|---|
  | receiveQueue | `LinkedBlockingQueue<Event>` (SessionManager 소유) | 모든 Reader | DispatcherLoop (`poll()`) |
  | sendQueue | `LinkedBlockingQueue<ServerMsg>` (Session마다) | DispatcherLoop | 그 세션의 Writer (`take()`) |
  | 세션 목록 | `ConcurrentHashMap<Long, Session>` (SessionManager) | Acceptor (`register`) | DispatcherLoop (`contains`·`deliver`·`remove`), 서버 종료 (`closeAll`) |

- **LEAVE는 그 연결의 마지막 이벤트다.** 같은 Reader가 마지막 메시지 뒤에 넣으므로 순서가 지켜진다. 응답 시간 초과로 DispatcherLoop가 먼저 퇴장시킨 연결은 세션 목록에서 빠지므로, 뒤늦게 꺼낸 메시지와 LEAVE는 무시한다.
- **느린 클라이언트는 자기 Writer만 막는다.** sendQueue가 사이에 있어서 DispatcherLoop와 다른 사람의 Writer는 계속 돈다.
- **DispatcherLoop는 바쁜 대기를 하지 않는다.** 큐가 비면 `poll()`이 바로 null을 돌려주고, 루프는 `Thread.sleep(TICK_MILLIS)`로 다음 주기를 기다린다. 인터럽트되면 인터럽트 상태를 복원하고 끝난다.

## tick 처리 순서

모든 요청은 같은 길을 지난다. 실선은 TCP, 점선은 서버 안 큐다. Reader·sendQueue·Writer는 세션마다 있지만 한 칸으로 합쳤다.

```mermaid
sequenceDiagram
    participant C as Client
    box Server
        participant R as Reader
        participant Q as receiveQueue
        participant D as DispatcherLoop
        participant SQ as sendQueue
        participant W as Writer
    end
    C->>R: JSON 한 줄
    R-->>Q: 세션 ID와 ClientMsg
    loop tick마다
        Note over D,SQ: 각 단계에서 보낼 메시지가 생기면 해당 큐에 바로 넣음
        Note over D: ① 로딩 시작 후 10초가 되면 취소
        Note over D: ② 경기 시간 진행 (직전 입력 기준)
        Q-->>D: 빌 때까지 poll()
        Note over D: ③ 메시지·퇴장 처리, 끝에 MOVED 전송
        Note over D: ④ 전원 로딩 완료이고 2초 지났으면 START, 열차 경기는 이어서 승객 배치
        Note over D: ⑤ 응답 10초 없는 연결 퇴장
        Note over D: ⑥ 경기 종료 시 최종 이동 상태와 GAME_RESULT 전송
        Note over D: ⑦ 결과 표시 후 필요하면 진행 동의를 묻고, 다음 경기 로딩 또는 로비 복귀
        Note over D: ⑧ 33ms마다 경기 이동 상태 전송 후 돌진 피하기에서는 강아지 상태 전송
        Note over D: ⑨ 3초마다 PING
    end
    SQ-->>W: take()
    W->>C: JSON 한 줄
```

- 순서가 판정을 정한다. ①이 ③보다 앞이라 10초가 된 tick에 온 LOAD_COMPLETE로는 시작하지 않는다. ④가 ③ 뒤라서 2초가 지난 뒤 온 마지막 LOAD_COMPLETE에는 그 tick에 바로 START를 보내고, 같은 tick의 퇴장은 START보다 먼저 취소로 반영된다.
- ②가 ③보다 앞이라 새 방향 입력을 지난 시간에 소급 적용하지 않는다.
- 열차 경기는 ②에서 마감하므로 그 주기의 ③에서 읽은 답부터 무시한다. ⑤까지 퇴장을 반영한 뒤 연결된 경기 참가자에게만 GAME_RESULT를 한 번 보낸다. 경기나 결과 표시 중 전원이 퇴장하면 바로 로비로 돌아간다.

## 계약

받는 메시지는 진행 단계(`GamePhase`)가 거른 뒤 처리한다. 표의 응답은 ③에서 sendQueue에 넣는다.

| 요청 | 서버 응답 (받는 사람) | 판정 |
|---|---|---|
| JOIN | WELCOME (본인), JOINED (다른 입장자), READY_STATE (전원) | 정원 초과·이름 중복·로비가 아니면 REJECT (본인). Writer가 REJECT를 쓴 뒤 연결을 닫는다 |
| MOVE | MOVED (다른 입장자) | tick마다 마지막 위치만 보낸다. 지도 밖 좌표와 경기 중 MOVE는 무시한다 |
| READY | READY_STATE (전원) | 방장의 요청이거나 상태가 그대로면 보내지 않는다 |
| START_REQUEST | MOVED (직전에 승인한 이동) 다음 LOAD_GAME (전원) | 방장이 아니거나, 현재 인원으로 시작할 수 있는 미니게임이 없거나, 준비하지 않은 참가자가 있으면 무시하고 사유(`NOT_HOST` 등)를 INFO 로그로 남긴다. 이후는 [로딩](#로딩) |
| LOAD_COMPLETE | 없음 | 그 회차의 준비만 표시한다. START는 ④가 보낸다 |
| GAME_MOVE_INPUT | 없음 | 현재 경기에 세션의 playerId로 방향을 넘긴다 |
| TRAIN_COUNT | 없음 | 진행 중인 열차 경기에서 세션의 playerId로 마지막 답을 저장한다. 음수는 무시한다. [순위 판정](../../minigames.md#11-키노피오-세기-참고-슈퍼-마리오-파티) |
| CONTINUE_VOTE | 없음 | RESULT에서 [진행 동의](#이탈-후-진행-동의)를 요청한 회차와 세션의 첫 응답만 받는다 |
| PONG | 없음 | 마지막 응답 시각을 서버의 현재 시각으로 기록한다. PONG의 `t`는 쓰지 않는다 |
| (연결 종료) | LEFT, READY_STATE (남은 입장자) | 로딩 참가자였으면 LOADING_CANCELLED도 보낸다 |

- **PING**: 값 `t`는 서버 단조 증가 시계의 밀리초다. 클라이언트는 해석하지 않고 그대로 돌려준다. 주기는 `Heartbeat.PING_INTERVAL_MILLIS`다.
- **응답 없음**: 마지막 응답 뒤 `Heartbeat.RESPONSE_TIMEOUT_MILLIS`(10초)가 지나면 ⑤에서 연결을 닫고 퇴장 처리한다. 절전이나 네트워크 끊김처럼 연결 종료 신호가 오지 않을 때를 잡기 위한 것이다.

## 이탈 후 진행 동의

경기 중이나 결과 표시 중에 참가자가 나가면 서버가 세션과 참가자 ID를 기록하고 남은 참가자에게 LEFT를 보낸다. 창을 닫은 경우와 연결이 끊긴 경우의 처리 방식은 같다. 현재 경기는 각 게임의 종료 규칙대로 진행한다.

⑦에서 결과를 5초간 표시한 뒤 남은 인원으로 시작할 수 있는 미진행 경기가 없으면 로비로 돌아간다. 다음 경기가 있고 이탈이 없으면 바로 로딩한다. 시작 인원보다 줄었다면 RESULT를 유지하고 남은 참가자에게 CONTINUE_REQUEST를 한 번 보낸다.

- 요청에는 마친 경기의 `loadingId`와 응답 제한 시간 `timeoutSeconds`가 들어간다. 응답은 같은 `loadingId`와 동의 여부 `agree`를 담는다. 다른 참가자의 선택은 공개하지 않는다.
- 서버가 요청한 시점부터 15초가 되기 전에 모두 동의하면 다음 경기를 로딩한다. 한 명이라도 거절하거나, 응답 시간이 끝나거나, 투표 중 한 명이 더 나가면 남은 참가자 모두 로비로 돌아간다. 전원이 나가면 즉시 경기 상태를 비운다.
- DispatcherLoop가 ③에서 표를 받고 ⑤까지 퇴장을 처리한 뒤 ⑦에서 판정한다. 마지막 동의와 퇴장이 같은 주기에 들어오면 퇴장을 반영한다. 계속 진행 동의는 로비 READY와 별개다.

## 돌진 피하기 강아지 상태

⑧에서 DispatcherLoop는 같은 tick의 GAME_MOVE_STATE 다음에 DOG_WAVE_STATE를 별도 JSON 한 줄로 보낸다. 퇴장과 응답 시간 초과 처리를 마친 뒤 남은 참가자에게 같은 목록을 SessionManager → Session → sendQueue → Writer 경로로 전달한다. 지연된 tick에서도 최신 상태 한 번만 보낸다.

```json
{"type":"DOG_WAVE_STATE","dogs":[{"id":0,"direction":"RIGHT","lane":1,"phase":"WARNING","x":0.0,"y":1.5},{"id":1,"direction":"RIGHT","lane":3,"phase":"WARNING","x":0.0,"y":3.5}]}
```

- `id`는 경기 안에서 강아지 한 마리를 식별한다. `lane`은 0부터 시작하며 LEFT·RIGHT는 행, DOWN은 열이다.
- `x`와 `y`는 경기장 왼쪽 위가 원점인 칸 단위 실수 좌표다. 오른쪽과 아래로 갈수록 커진다.
- `WARNING`은 해당 줄의 돌진 예고다. 같은 ID가 `CHARGING`으로 바뀌면 예고를 끝내고 받은 위치에 강아지를 표시한다.
- 매번 전체 목록을 교체한다. 누락된 ID는 제거하며 `{"type":"DOG_WAVE_STATE","dogs":[]}`를 받으면 예고와 강아지를 모두 지운다.

## 열차 승객 배치

④에서 열차 경기의 START를 보낸 바로 다음에 TRAIN_PASSENGERS를 참가자 전원에게 한 번 보낸다. 승객은 경기를 만들 때 서버가 정하고 경기 중에는 바뀌지 않는다. START보다 먼저 보내면 아직 로딩 화면이 받아 버리므로 START 뒤에 보낸다.

```json
{"type":"TRAIN_PASSENGERS","players":[{"playerId":0,"passengers":[{"id":0,"appearance":2,"footX":665.0,"footY":495.0,"depthY":585.0,"facingDirection":"RIGHT"}]},{"playerId":1,"passengers":[{"id":0,"appearance":0,"footX":900.0,"footY":610.0,"depthY":610.0,"facingDirection":"LEFT"}]}]}
```

- `players`는 START 순서다. 2×2 칸에 모든 참가자의 객차를 그리므로 본인 것만이 아니라 전원의 배치를 보낸다.
- 참가자마다 승객 위치와 생김새는 다르고 수는 같다.
- `footX`·`footY`는 객차 픽셀 기준 발밑 가운데다. `depthY`는 그림 크기와 그리는 순서를 정하는 깊이로, 좌석 승객은 발 y와 다르다.
- 승객이 많아 한 줄이 길어서 송수신 로그는 TRACE로 남기고, TrainMatch가 배치 메시지를 만들 때 참가자 수와 승객 수를 INFO로 기록한다.

## 로딩

```mermaid
sequenceDiagram
    participant A as Client A
    participant D as DispatcherLoop
    participant B as Client B
    Note over D: START_REQUEST 승인, LOADING (0초)
    D->>A: LOAD_GAME loadingId, gameType
    D->>B: LOAD_GAME loadingId, gameType
    A->>D: LOAD_COMPLETE loadingId
    B->>D: LOAD_COMPLETE loadingId
    alt 전원 완료이고 2초가 지난 tick
        Note over D: 참가자 전원 입장 확인, PLAYING
        D->>A: START
        D->>B: START
        opt 열차 승객 세기
            D->>A: TRAIN_PASSENGERS
            D->>B: TRAIN_PASSENGERS
        end
    else START 전에 A 퇴장
        Note over D: LOBBY
        D->>B: LEFT, LOADING_CANCELLED, READY_STATE
    else 10초까지 전원 완료하지 못함
        Note over D: LOBBY
        D->>A: LOADING_CANCELLED, READY_STATE
        D->>B: LOADING_CANCELLED, READY_STATE
    end
```

- **종류**: 승인할 때 현재 인원으로 시작할 수 있는 미니게임 중 하나를 `GameManager`가 무작위로 골라 `gameType`에 싣는다. 무작위 생성기는 주입받아 테스트에서 고정한다.
- **시간**: LOADING으로 바꾼 tick부터 센다. 클라이언트가 LOAD_GAME을 받았는지 서버는 알 수 없어서 보낸 시점이 기준이다. 시계는 응답 시간 초과와 같은 단조 증가 밀리초다.
- **최소 2초**: `LoadingTiming.MIN_LOADING_MILLIS`. 로딩 화면이 깜빡이고 지나가지 않게 하려는 값이고, 클라이언트 진행 바도 받은 시점부터 같은 상수로 잰다.
- **START 직전 확인**: 참가자가 모두 입장 중인지 다시 보고, 빠졌으면 START 없이 취소한다.
- **취소**: 준비를 마친 참가자라도 한 명이 나가면 취소한다. 취소되면 방장을 뺀 참가자의 준비가 풀린다. LOADING_CANCELLED는 한 번만 보낸다.
- **무시**: 이전 회차, 비참가자, 중복으로 온 LOAD_COMPLETE.

## 연결 닫기

```mermaid
sequenceDiagram
    participant C as Client
    box Server
        participant R as Reader
        participant W as Writer
        participant S as Session
        participant Q as receiveQueue
        participant L as DispatcherLoop
        participant M as SessionManager
    end

    alt 클라이언트가 연결을 닫음
        C-xR: readLine()이 null 반환
        R->>Q: Leave(sessionId)
        R->>S: close()
        S->>W: 소켓 닫기, interrupt()
        W->>S: close() 다시 호출, 바로 반환
    else Writer 전송 실패 또는 REJECT 전송 완료
        W->>S: close()
        S-xR: 소켓이 닫혀 읽기 종료
        R->>Q: Leave(sessionId)
        R->>S: close() 다시 호출, 바로 반환
    else 응답 시간 초과
        L->>M: deliver(Close)
        M->>S: close()
        S-xR: 소켓이 닫혀 읽기 종료
        Note over L: 큐를 기다리지 않고 바로 퇴장 처리
    end

    opt 응답 시간 초과가 아닌 경우
        Q-->>L: Leave를 꺼냄
    end
    Note over L: 입장자·응답 기록·세션 목록에서 제거. 뒤늦은 Leave는 무시
    opt 실제 입장자였으면
        L->>M: deliver(Send)
        M-->>W: 남은 입장자에게 LEFT
    end
```

- Reader와 Writer는 끝날 때 모두 `Session.close()`를 부른다. `AtomicBoolean` CAS를 먼저 통과한 쪽만 소켓을 닫고 Writer를 깨운다.
- 소켓을 닫으면 `readLine()`·`write()`에서 막힌 스레드는 예외로 깨어난다. `sendQueue.take()`에서 기다리는 Writer는 소켓을 닫아도 깨어나지 않아서 `interrupt()`로 깨운다.

## 서버 전체 종료

`ServerMain`은 JVM shutdown hook과 `finally`에서 `Server.close()`를 부른다. `close()`는 `closing`의 CAS로 종료를 한 번만 승인하고, 두 번째 호출은 바로 반환한다.

```mermaid
sequenceDiagram
    participant Caller as ServerMain / shutdown hook
    participant Server
    participant Listener as ServerSocket
    participant Manager as SessionManager
    participant Session
    participant Dispatcher as DispatcherLoop
    Caller->>Server: close()
    Note over Server: CAS로 종료 시작 승인, lifecycle 잠금 안에서 자원 참조 확보
    Server->>Listener: close()
    Server->>Manager: closeAll()
    loop 등록된 모든 연결 (JOIN 전 연결 포함)
        Manager->>Session: close()
    end
    Server->>Dispatcher: interrupt()
    Server->>Dispatcher: 남은 시간만큼 join (전체 3초)
    Server-->>Caller: 성공 또는 실패·시간 초과 기록
```

- Acceptor는 `accept()`로 받은 소켓의 Session 생성과 등록을 `lifecycle` 잠금 안에서 한다. 종료가 시작된 뒤 받은 연결은 등록하지 않고 바로 닫는다.
- 리스너, 세션, 루프의 정리 실패는 각각 기록하고 다음 자원 정리를 계속한다.
- DispatcherLoop의 `join`은 잠금 밖에서 기다린다. 기다리는 중 인터럽트되면 인터럽트 상태를 복원한다. 종료를 부른 스레드가 DispatcherLoop 자신이면 `join`하지 않는다.
