# v2 확대도: 클라이언트 시간 순서

> [전체도](README.md)의 화살표를 시간 순서로 펼친 것. 핵심 두 장면만 그린다. 예외 처리와 타이머는 [상세도](detail.svg)에 있다.

- 실선 = TCP, 점선 = 클라이언트 안 전달 (sendQueue, `invokeLater`), 끝이 ✕ = 끊긴 연결
- 서버 안쪽은 한 칸으로 합쳤다.

## 입장

```mermaid
sequenceDiagram
    box Client
        participant M as main
        participant E as EDT
        participant W as Writer
        participant R as Reader
    end
    participant S as Server

    M->>S: new Client(host, port) 연결
    M-->>E: invokeLater(startClient(...))
    Note over M: 할 일 끝, main 종료
    Note over E: 창 · 타이머 · 방향키 준비
    E-->>R: client.start(콜백)로 Reader · Writer 시작
    E-->>W: send(JOIN) → sendQueue
    W->>S: JOIN name, character
    S->>R: WELCOME id, players
    R-->>E: invokeLater(handleServerMessageIfOpen(WELCOME))
    Note over E: 내 id 저장, 접속자 전원 추가<br/>다음 프레임부터 그려지고 방향키로 이동
    S->>R: JOINED player (나중에 들어온 사람)
    R-->>E: invokeLater(handleServerMessageIfOpen(JOINED))
    Note over E: 새 접속자 추가
```

- **연결은 `main`에서**: 서버가 없으면 몇 초 기다릴 수 있어서 EDT에서 하지 않는다. 실패하면 대화상자를 띄우고 여기서 끝난다
- **Reader를 창보다 늦게 시작**: 첫 `WELCOME`이 왔을 때 반영할 창과 상태가 이미 있어야 한다
- **다른 참가자의 퇴장**: Reader가 받은 `LEFT id`도 같은 콜백으로 EDT에 전달한다. 현재 화면 컨트롤러가 해당 ID를 자기 화면 상태에서 제거하면 다음 타이머 프레임부터 그리지 않는다. 로딩 취소 시 로비 상태 반영은 [로딩·시작·취소](../../client-structure.md#로딩시작취소)을 따른다. 이미 없는 ID는 무시한다.
- **화면 반영은 항상 EDT**: Reader는 `invokeLater`로 넘기기만 한다. `WELCOME` 전에는 내 고양이가 없어서 타이머가 이동을 건너뛴다

## 경기 로딩

```mermaid
sequenceDiagram
    box Client
        participant E as EDT
        participant W as Writer
        participant R as Reader
    end
    participant S as Server

    S->>R: LOAD_GAME loadingId, gameType
    R-->>E: invokeLater(handleServerMessageIfOpen(LOAD_GAME))
    Note over E: 로딩 화면으로 교체하고 경기 화면을 준비<br/>로딩 표시 후 해당 경기 튜토리얼과 5초 카운트다운
    E-->>W: send(LOAD_COMPLETE) → sendQueue
    W->>S: LOAD_COMPLETE loadingId
    Note over E: 전원 준비까지 튜토리얼 화면에서 대기<br/>키 입력 전송 안 함
    S->>R: START players
    R-->>E: invokeLater(handleServerMessageIfOpen(START))
    Note over E: 경기 화면에 START 반영 후 창에 표시
    opt 열차 승객 세기
        S->>R: TRAIN_PASSENGERS players
        R-->>E: invokeLater(handleServerMessageIfOpen(TRAIN_PASSENGERS))
    end
    loop PLAYING 진입 후 33ms마다
        S->>R: GAME_MOVE_STATE players
        opt 돌진 피하기
            S->>R: DOG_WAVE_STATE dogs
            R-->>E: invokeLater(handleServerMessageIfOpen(DOG_WAVE_STATE))
        end
    end
```

- **EDT에서 파일을 읽지 않는다**: 로딩 배경, 튜토리얼과 경기 에셋은 앱 시작 때 main 스레드가 미리 읽어 둔다. EDT는 이미 읽은 그림으로 화면 객체만 만든다
- **준비 시간**: EDT가 LOAD_GAME 처리를 시작한 때부터 튜토리얼을 마치고 LOAD_COMPLETE를 sendQueue에 넣을 때까지를 로그에 남긴다.
- 취소·실패·중복 처리 규칙은 [로딩·시작·취소](../../client-structure.md#로딩시작취소)에 있다

## 창 닫기

```mermaid
sequenceDiagram
    box Client
        participant E as EDT
        participant W as Writer
        participant R as Reader
    end
    participant S as Server

    Note over E: windowClosed
    E->>E: timer.stop()
    E-xS: client.close() → 소켓 닫기
    E-->>W: interrupt()
    Note over W: take()에서 InterruptedException → 끝
    Note over R: readLine()에서 SocketException → 끝
    Note over E,R: 남은 스레드가 없어 프로세스 종료
```

- **`close()`는 한 번만**: 서버가 먼저 끊으면 Reader가, 쓰기에 실패하면 Writer가 같은 `close()`를 부른다. 누가 먼저 부르든 실제로 닫는 건 한 번이다
- **Writer는 interrupt로 깨운다**: `take()`로 잠든 Writer는 소켓이 닫혀도 깨지 않는다

## 연결 끊김과 재연결

Reader 또는 Writer가 끝나면 Client.close()의 CAS를 통과한 한 번의 종료만 콜백으로 전달한다.
ClientFrontController는 콜백을 EDT로 넘기고 이동 전송·프레임 타이머를 중단한 뒤 연결 종료 안내를 띄운다.
사용자가 창을 닫았거나 REJECT를 받은 경우에는 추가 연결 종료 안내를 생략한다.

연결 종료 안내는 확인과 재연결 시도 버튼을 제공한다. 확인은 창을 닫는다.
ReconnectController는 SwingWorker의 작업 스레드에서 기존 서버 주소로 새 Client를 생성하고, 성공하면 ClientMain이 전달한 시작 콜백을 EDT에서 호출한다.
연결 제한 시간은 5초이며 성공하면 EDT에서 새 로비를 열고 이전과 같은 JOIN을 보낸다. 고양이 번호는 서버가 다시 배정하므로 이전과 다를 수 있다.
실패하면 상세 원인은 로그에 기록하고 화면에는 연결 실패만 표시하며 다시 선택할 수 있다.
재연결 대기 중 창을 닫았다면 나중에 성공한 연결도 닫는다.

현재 별도 접속 화면은 없으며 연결 종료 후 재접속 선택 대화상자가 복귀 흐름을 대신한다.
두 PC에서 창 닫기·네트워크 단절과 Swing 버튼 동작은 별도로 수동 확인해야 한다.
