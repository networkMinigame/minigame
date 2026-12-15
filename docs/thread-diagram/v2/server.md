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
| **DispatcherLoop** | 1 | 33ms마다 receiveQueue를 비운다. 입장·이동·준비·게임 시작·로딩 완료를 처리하고, PING 전송과 응답·로딩 시간 초과도 여기서 판단한다 | PlayerManager, LobbyHostAndReady, GameManager, 응답 시각 기록, SessionManager를 통한 전송 |
| **Writer** | 접속당 1 | 자기 sendQueue에서 `take()`로 꺼내 JSON 한 줄로 쓴다. REJECT를 보낸 뒤에는 스스로 끝나며 연결을 닫는다 | 자기 소켓 출력 |

## 지켜야 할 것

- **소켓에 쓰는 건 Writer뿐이다.** 다른 스레드가 직접 쓰면 두 메시지가 한 줄에 섞인다. DispatcherLoop도 `SessionManager.send()`로 sendQueue에 넣기만 한다.
- **게임 상태는 DispatcherLoop 스레드만 바꾼다.** PlayerManager의 입장자 목록, LobbyHostAndReady의 입장 순서·준비 목록, GameManager가 소유한 GameProgress의 진행 단계·로딩 회차와 현재 경기, `lastResponseMillisBySession`은 이 스레드에서만 읽고 쓴다. 그래서 이 객체들에는 락이 없다.
- **현재 게임의 호출 계약:** GameManager.currentGame()은 MiniGame 인터페이스로 현재 경기를 제공한다. 방향 입력 설정은 MiniGame.setPressedDirections로, 경과 시간 갱신은 MiniGame.updateGame, 이동 상태 조회는 MiniGame.playerMoveStates로 호출하며, 이동 계산과 조회 목록 생성은 구현체인 DodgeMatch가 맡는다. DispatcherLoop는 PLAYING에서만 현재 게임을 갱신한다. 직전 입력으로 경과 시간을 먼저 진행한 뒤 큐의 새 방향 입력을 저장하며, 경기 시작 시각을 첫 갱신 기준으로 삼는다. 세션에 배정된 playerId로 입력을 전달하고 퇴장 시 저장된 방향을 비운다. 경기 중 로비 좌표 MOVE는 무시한다. 경기 위치·방향 전송과 클라이언트 반영은 아직 연결하지 않았다.
- **스레드끼리 공유하는 데이터는 세 곳이다.** 종료 플래그(`Server.closing`, `Session.closed`)는 [서버 전체 종료](#서버-전체-종료)와 [연결 닫기](#연결-닫기)에서 다룬다.

  | 공유 대상 | 타입 | 넣는 쪽 | 꺼내거나 읽는 쪽 |
  |---|---|---|---|
  | receiveQueue | `LinkedBlockingQueue<Event>` (SessionManager 소유) | 모든 Reader | DispatcherLoop (`poll()`) |
  | sendQueue | `LinkedBlockingQueue<ServerMsg>` (Session마다) | DispatcherLoop | 그 세션의 Writer (`take()`) |
  | 세션 목록 | `ConcurrentHashMap<Long, Session>` (SessionManager) | Acceptor (`register`) | DispatcherLoop (`send`·`remove`·`closeSession`), 서버 종료 (`closeAll`) |

- **LEAVE는 그 연결의 마지막 이벤트다.** 같은 Reader가 마지막 메시지 뒤에 넣으므로 순서가 지켜진다. 응답 시간 초과로 DispatcherLoop가 먼저 퇴장시킨 연결은 세션 목록에서 빠지므로, 뒤늦게 꺼낸 메시지와 LEAVE는 무시한다.
- **느린 클라이언트는 자기 Writer만 막는다.** sendQueue가 사이에 있어서 DispatcherLoop와 다른 사람의 Writer는 계속 돈다.
- **DispatcherLoop는 바쁜 대기를 하지 않는다.** 큐가 비면 `poll()`이 바로 null을 돌려주고, 루프는 `Thread.sleep(TICK_MILLIS)`로 다음 주기를 기다린다. 인터럽트되면 인터럽트 상태를 복원하고 끝난다.

## 주고받는 순서

실선은 TCP, 점선은 서버 안 큐를 거친 전달이다. Reader와 Writer는 세션마다 있지만 그림에서는 한 칸으로 합쳤다.

```mermaid
sequenceDiagram
    participant A as Client A
    box Server
        participant R as Reader
        participant GL as DispatcherLoop
        participant W as Writer
    end
    participant B as Client B

    A->>R: JOIN
    R-->>GL: receiveQueue (A의 세션 ID, JOIN)
    Note over GL: 입장 등록, playerId 부여
    GL-->>W: A에게 WELCOME, B에게 JOINED, 입장자 전원에게 READY_STATE
    W->>A: WELCOME
    W->>B: JOINED
    W->>A: READY_STATE hostId, readyIds
    W->>B: READY_STATE hostId, readyIds

    loop 3초마다
        GL-->>W: 입장자 전원에게 PING
        W->>A: PING t
        A->>R: PONG t
        R-->>GL: receiveQueue (PONG)
        Note over GL: 마지막 응답 시각 = 서버 현재 시각
    end

    B->>R: READY true
    R-->>GL: receiveQueue (READY)
    Note over GL: 방장이 아닌 B의 준비 표시, 바뀌었을 때만 전송
    GL-->>W: 입장자 전원에게 READY_STATE
    W->>A: READY_STATE
    W->>B: READY_STATE

    A->>R: START_REQUEST
    R-->>GL: receiveQueue (START_REQUEST)
    Note over GL: 방장 여부, 인원(2~4명), 전원 준비 확인, LOADING
    GL-->>W: 참가자에게 LOAD_GAME loadingId
    W->>A: LOAD_GAME
    W->>B: LOAD_GAME
    alt 전원 로딩 완료
        A->>R: LOAD_COMPLETE loadingId
        B->>R: LOAD_COMPLETE loadingId
        R-->>GL: receiveQueue (LOAD_COMPLETE ×2)
        Note over GL: 전원 완료, PLAYING
        GL-->>W: 입장자 전원에게 START
        W->>A: START
        W->>B: START
    else 로딩 중 A 퇴장
        R-->>GL: receiveQueue (Leave A)
        Note over GL: LOBBY
        GL-->>W: 남은 입장자에게 LEFT, LOADING_CANCELLED loadingId, READY_STATE
        W->>B: LEFT
        W->>B: LOADING_CANCELLED
        W->>B: READY_STATE
    else LOADING 전환 후 10초
        Note over GL: LOBBY
        GL-->>W: 입장자 전원에게 LOADING_CANCELLED loadingId, READY_STATE
        W->>A: LOADING_CANCELLED
        W->>B: LOADING_CANCELLED
        W->>A: READY_STATE
        W->>B: READY_STATE
    end
```

- **입장 거절**: 정원 초과, 이름 중복, 게임 진행 중이면 REJECT를 보낸다. Writer가 REJECT를 쓴 뒤 연결을 닫는다.
- **PING**: 값 `t`는 서버 단조 증가 시계의 밀리초다. 클라이언트는 해석하지 않고 그대로 돌려준다. 주기는 `DispatcherLoop.PING_INTERVAL_MILLIS`다.
- **응답 없음**: 마지막 응답 뒤 `RESPONSE_TIMEOUT_MILLIS`(10초)가 지나면 DispatcherLoop가 연결을 닫고 퇴장 처리한다. 절전이나 네트워크 끊김처럼 연결 종료 신호가 오지 않을 때를 잡기 위한 것이다.
- **시작 거절**: 방장이 아니거나, 2명 미만이거나, 준비하지 않은 참가자가 있으면 무시하고 사유(`NOT_HOST` 등)를 INFO 로그로 남긴다. 로딩이 취소되면 방장을 뺀 참가자의 준비가 풀린다.
- **로딩**: 로딩 직전에 승인한 이동은 MOVED로 먼저 보내고 그다음 LOAD_GAME을 보낸다. 이전 회차, 비참가자, 중복으로 온 LOAD_COMPLETE는 무시한다. 참가자가 한 명이라도 나가면 준비를 마친 참가자라도 경기를 취소하고 LOBBY로 돌아간다. LOADING으로 바꾼 tick부터 10초가 지나도 같은 방식으로 취소한다. 클라이언트가 LOAD_GAME을 받았는지는 서버가 알 수 없다. 그래서 받은 시점이 아니라 보낸 시점부터 센다. 시간은 응답 시간 초과와 같은 단조 증가 시계의 밀리초다. 로딩 시간 초과는 그 tick의 메시지와 퇴장보다 먼저 확인한다. 그래서 10초가 된 tick에 들어온 LOAD_COMPLETE로는 시작하지 않고, LOADING_CANCELLED는 한 번만 보낸다.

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
        L->>S: closeSession(sessionId)
        S-xR: 소켓이 닫혀 읽기 종료
        Note over L: 바로 퇴장 처리. 뒤늦은 Leave는 무시
    end

    Q-->>L: 다음 주기에 Leave 꺼냄
    Note over L: 입장자·응답 기록·세션 목록에서 제거
    opt 실제 입장자였으면
        L-->>W: 남은 입장자에게 LEFT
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
    participant Loop as DispatcherLoop
    Caller->>Server: close()
    Note over Server: CAS로 종료 시작 승인, lifecycle 잠금 안에서 자원 참조 확보
    Server->>Listener: close()
    Server->>Manager: closeAll()
    loop 등록된 모든 연결 (JOIN 전 연결 포함)
        Manager->>Session: close()
    end
    Server->>Loop: interrupt()
    Server->>Loop: 남은 시간만큼 join (전체 3초)
    Server-->>Caller: 성공 또는 실패·시간 초과 기록
```

- Acceptor는 `accept()`로 받은 소켓의 Session 생성과 등록을 `lifecycle` 잠금 안에서 한다. 종료가 시작된 뒤 받은 연결은 등록하지 않고 바로 닫는다.
- 리스너, 세션, 루프의 정리 실패는 각각 기록하고 다음 자원 정리를 계속한다.
- DispatcherLoop의 `join`은 잠금 밖에서 기다린다. 기다리는 중 인터럽트되면 인터럽트 상태를 복원한다. 종료를 부른 스레드가 DispatcherLoop 자신이면 `join`하지 않는다.
