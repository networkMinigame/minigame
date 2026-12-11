# v1 확대도: 주고받는 순서

> #33에서는 JOIN 응답과 LEAVE에 따른 목록 제거를 구현했다. #35에서 서버의 LEFT 전송과 클라이언트의 플레이어 제거를 추가했다. 3초 주기의 PING 전송과 클라이언트 Reader의 PONG 응답까지 구현했다. 서버는 JOIN 시각을 응답 대기 기준으로 기록하고, PONG을 처리할 때 서버 현재 시각으로 갱신한다. 마지막 응답 이후 10초가 지나면 연결을 닫고 LEFT를 전송한다. 정원 초과·이름 중복은 REJECT 전송 후 종료하며 클라이언트는 대화상자로 이유를 표시한다. 접속 화면 복귀는 아직 구현 전이며, 채팅은 후속 이슈의 설계다.

> [전체도](README.md)의 TCP 화살표와 서버 안 스레드를 시간 순서로 펼친 것.

- 실선 = TCP (네트워크), 점선 = 서버 안 큐 (스레드끼리 전달), 끝이 ✕ = 끊긴 연결
- `Writer A / B`는 세션마다 있는 Writer 스레드(와 그 sendQueue)를 한 칸으로 합친 것

## 입장 · 채팅 · 핑

```mermaid
sequenceDiagram
    participant A as Client A
    box Server
        participant RA as Reader A
        participant GL as DispatcherLoop
        participant SQ as Writer A / B
    end
    participant B as Client B (id=0)

    A->>RA: JOIN name=Kim
    RA-->>GL: receiveQueue (A의 세션 ID, JOIN)
    Note over GL: id=1 부여, 세션 목록에 추가
    GL-->>SQ: A sendQueue에 WELCOME, B sendQueue에 JOINED
    SQ->>A: WELCOME id=1, players
    SQ->>B: JOINED id=1 Kim

    A->>RA: CHAT "hi"
    RA-->>GL: receiveQueue (from=1, CHAT)
    GL-->>SQ: 모든 sendQueue에 CHAT from=1
    SQ->>A: CHAT from=1 "hi"
    SQ->>B: CHAT from=1 "hi"

    loop 3초마다
        GL-->>SQ: A sendQueue에 PING t
        SQ->>A: PING t
        A->>RA: PONG t
        RA-->>GL: receiveQueue (from=1, PONG)
        Note over GL: rtt = now - t, 마지막 PONG 시각 기록
    end
```

- **입장**: 접속 직후 `JOIN`. DispatcherLoop가 id를 주고 세션 목록에 넣은 뒤, 본인에게 `WELCOME`(내 id, 현재 접속자), 나머지에게 `JOINED`. 목록에 들어가기 전에는 broadcast를 받지 않음
- **거절**: 4명이 찼거나 닉네임이 겹치면 `REJECT` 후 연결 종료
- **채팅**: 보낸 사람(`from`)은 Reader 스레드가 붙임. 내가 친 것도 바로 출력하지 않고 **서버가 돌려준 `CHAT`을 출력**. 그래야 모두 같은 순서로 봄
- **핑**: PING의 시각 값은 서버 단조 증가 시계의 밀리초 값이며 달력 시각이 아니다. 클라이언트는 이 값을 해석하지 않고 그대로 돌려준다. DispatcherLoop가 3초마다 `PING t`(서버 시각). 돌아온 `PONG t`로 왕복 시간을 계산하고 마지막 PONG 시각을 기록

## 나감

```mermaid
sequenceDiagram
    participant A as Client A
    box Server
        participant RA as Reader A
        participant GL as DispatcherLoop
        participant SQ as Writer A / B
    end
    participant B as Client B (id=0)

    alt 정상 종료 (창 닫기, Ctrl+C)
        A-xRA: 연결 닫힘
        Note over RA: readLine() = null
        RA-->>GL: receiveQueue LEAVE (A의 세션 ID)
        Note over GL: 세션 목록에서 1 제거
        GL-->>SQ: B sendQueue에 LEFT, A sendQueue에 종료 신호
        SQ->>B: LEFT id=1
        Note over SQ: Writer A 종료, 소켓 닫음
    else 응답 없음 (절전, 네트워크 끊김)
        SQ-xA: PING t (PONG 안 옴)
        Note over GL: 10초 동안 PONG 없음 → 1 제거, 소켓 닫음
        GL-->>SQ: B sendQueue에 LEFT
        SQ->>B: LEFT id=1
        Note over RA: 소켓이 닫혀 예외로 깨어남
        RA-->>GL: receiveQueue LEAVE (A의 세션 ID)
        Note over GL: 이미 목록에 없음 → 무시
    end
```

- **응답 없음**은 노트북 절전, Tailscale 끊김처럼 연결이 닫혔다는 신호가 안 오는 경우. 이때 `readLine()`은 끝없이 기다리므로 PING으로 판정
- **나감은 두 번 올 수 있다**는 전제로 처리 (DispatcherLoop가 끊은 뒤 Reader A도 LEAVE를 넣음)

## 메시지 목록

한 줄(`\n`까지)에 JSON 하나. `type`으로 종류를 구분하고, 나머지 필드는 아래 표의 순서대로 나간다. 코드는 `networkgame.protocol`의 `ClientMsg`·`ServerMsg`.

```json
{"type":"JOIN","name":"Kim","character":2}
```

| 방향 | 메시지 | 필드 |
|---|---|---|
| 클라 → 서버 | `JOIN` | name, character (고른 고양이 번호) |
| | `CHAT` | text |
| | `PONG` | t (받은 PING 값 그대로) |
| | `MOVE` | x, y, direction (로비 위치와 바라보는 방향) |
| | `READY` | ready |
| | `START_REQUEST` | 없음 (MVP: 입장자의 즉시 시작 요청) |
| 서버 → 클라 | `WELCOME` | id (받는 사람의 playerId), players (본인 포함 접속자의 id·name·character·x·y·direction) |
| | `REJECT` | reason (`FULL`, `NAME_TAKEN`, `GAME_STARTED`) |
| | `JOINED` | player (`WELCOME`의 players 한 칸과 같은 모양) |
| | `LEFT` | id |
| | `CHAT` | from, text |
| | `PING` | t |
| | `MOVED` | id, x, y, direction |
| | `READY_STATE` | readyIds (준비한 playerId 목록) |
| | `START` | 없음 |
| 서버 내부 (`receiveQueue`만) | `LEAVE` | 해당 세션의 세션 ID |

- 클라이언트 메시지에는 보낸 사람을 넣지 않는다. 서버 Reader가 받은 소켓으로 붙인다 (`CHAT`의 from도 서버가 채움)
- 깨진 JSON, 줄 전체가 `null`인 경우, 모르는 `type`, 빠졌거나 null이거나 남는 필드는 변환할 때 예외가 난다. 받는 쪽은 그 줄만 버리고 로그를 남긴다

## 정한 숫자 (기준안)

| 항목 | 값 |
|---|---|
| PING 주기 | 3초 |
| 응답 없음 판정 | 10초 |
| 최대 인원 | 4명 |
| 채팅 길이 | 200자 (`readLine()`은 줄 끝까지 무제한으로 읽으므로 서버에서 자름) |


## MVP 게임 시작 (#38)

현재 MVP는 전원 준비 대신 입장자 한 명의 게임 시작 버튼으로 시작한다.
클라이언트가 START_REQUEST를 sendQueue에 넣으면 DispatcherLoop가 입장 여부를 검사하고
아래 경기 참가자 확정 조건을 만족하면 모든 입장자에게 START를 한 번 보낸다.
시작 후 입장 처리는 [서버 진행 단계별 요청 정책](#서버-진행-단계별-요청-정책)을 따른다.
클라이언트 EDT는 START 수신 시 경기장 배경과 창 제목을 어깨빵 피하기로 전환한다.
경기장 그림은 main에서 로비 에셋과 함께 미리 읽으며 EDT에서 파일을 읽지 않는다.

이 단계는 경기장 진입과 기존 이동 동기화 연결까지다.
강아지 돌진, 충돌, 목숨, 탈락·승패 판정은 아직 구현하지 않았다.
전원 준비·READY_STATE는 기존 #38의 원안이며 이번 MVP에서는 적용하지 않는다.

## 서버 진행 단계별 요청 정책

GameProgress는 단계 전이만 관리하고 DispatcherLoop는 입장자 확인·요청 전달·응답 전송을 담당한다.
현재 경기 이동 메시지가 별도로 없으므로 PLAYING에서도 기존 MOVE를 유지한다. 서버 기준 경기 입력으로의 교체는 #74에서 수행한다.

| 요청 | LOBBY | PLAYING | RESULT |
|---|---|---|---|
| JOIN | 처리 | GAME_STARTED로 거절 | GAME_STARTED로 거절 |
| PONG | 처리 | 처리 | 처리 |
| MOVE | 처리 | 기존 이동 유지 | 무시 |
| START_REQUEST | [경기 참가자 확정 조건](#경기-참가자-확정-72)을 만족한 최초 요청 승인 | 무시 | 무시 |
| READY, CHAT | 미구현으로 무시 | 무시 | 무시 |
| 내부 LEAVE, 시간 초과 | 정리 | 정리 | 정리 |

단계 정책과 별개로 거절·미등록 연결의 요청은 무시한다. 게임 시작 후 신규 JOIN은 GAME_STARTED를 전송한 뒤 닫는다. 이미 입장한 연결의 중복 JOIN은 상태를 바꾸지 않는다.
RESULT는 정책 검증만 하며 실제 전환 조건은 #77에서 연결한다.

## 경기 참가자 확정 (#72)

경기장은 왼쪽 위를 (0, 0)으로 하는 5×5 논리 좌표를 사용한다. 한 칸의 크기는 1이며 픽셀 확대는 클라이언트가 담당한다. 시작점은 중앙 3×3 영역의 네 모서리 칸 중심에 배정한다.

로비에 입장한 참가자의 시작 요청을 처리할 때 현재 참가자 2~4명으로 경기 명단을 고정한다. 입력 순서인 로비 입장 순서대로 시작 위치를 배정하며 ID·이름·색상은 유지한다. 중복 시작 요청으로 명단이나 배치를 다시 만들지 않는다.

퇴장과 시작 요청은 같은 receiveQueue에 등록된 순서로 처리한다. 시작 요청보다 먼저 처리된 퇴장자는 초기 명단에서 제외한다. 퇴장 후 한 명만 남으면 로비를 유지하고 START를 보내지 않는다. 이미 큐에 들어온 시작 요청보다 나중에 등록된 퇴장은 시작 후 퇴장으로 처리한다.

시작 후 신규 입장 허용 여부와 거절 응답은 [서버 진행 단계별 요청 정책](#서버-진행-단계별-요청-정책)을 따른다. 게임 시작 후 퇴장했다고 신규 입장을 다시 허용하지 않는다. 시작 좌표를 클라이언트에 전달하고 화면에 반영하는 작업은 #73에서 연결한다.
