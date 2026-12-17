# 스레드 구조도 v2

> 이 문서는 M1 GUI 클라이언트(#34)를 다룬다. 클라이언트 시간 순서는 [sequence.md](sequence.md) (입장, 경기 로딩, 창 닫기), 서버 스레드·공유 상태·연결 종료는 [server.md](server.md)에 있다.

## 이름

서버와 클라이언트가 같은 이름을 쓴다.

| 이름 | 뜻 |
|---|---|
| **Reader** | 소켓에서 한 줄씩 읽는 스레드. 클래스는 `ReadHandler` |
| **Writer** | 자기 sendQueue에서 꺼내 소켓에 쓰는 스레드. 클래스는 `WriteHandler` |
| **sendQueue** | Writer마다 하나 있는 보낼 메시지 큐 (`LinkedBlockingQueue`) |
| **receiveQueue** | 서버에 하나. 모든 Reader가 넣고 DispatcherLoop만 꺼낸다 |
| **Acceptor** | 서버에서 접속을 받아 Session을 만드는 스레드 |
| **DispatcherLoop** | 서버에서 요청을 처리하고 응답을 만드는 단일 스레드 (`dispatcher-loop`) |
| **EDT** | 클라이언트의 Swing 화면 스레드 |

`ReadHandler`·`WriteHandler`는 서버(`networkgame.server.session`)와 클라이언트에 같은 이름으로 있고 패키지로 구분한다. `java.io.Reader`/`Writer`와 겹치지 않게 `Handler`를 붙였다.

## 전체도: 스레드 배치

![v2 클라이언트 전체도](overview.svg)

## 상세도: 받기 · 보내기 · 끝내기

![v2 클라이언트 상세도](detail.svg)

색과 선 규칙은 [`svg.py`](../svg.py) 첫 주석이 단일 출처다.

## 스레드별 역할

`main`은 그림을 읽고 서버에 연결한 뒤 창 띄우기를 EDT(Swing의 화면 스레드)에 넘기고 끝난다. 그 뒤로 남는 스레드는 아래 셋이다.

| 스레드 | 개수 | 하는 일 | 만질 수 있는 것 |
|---|---|---|---|
| **EDT** | 1 | 방향키·타이머로 내 고양이 이동, 화면 그리기. 33ms마다 로비에서는 위치·방향이 바뀌면 MOVE를, 경기에서는 누른 방향 집합이 바뀌면 GAME_MOVE_INPUT을 sendQueue에 넣음. Reader가 넘긴 메시지로 로비 상태 갱신(MOVED가 100ms 끊긴 고양이는 멈춤). 창을 닫으면 연결을 닫음 | 로비·경기 상태, sendQueue (넣기만) |
| **Writer** | 1 | sendQueue에서 `take()` → JSON 한 줄로 바꿔 소켓에 쓰기 | 소켓 출력 |
| **Reader** | 1 | 소켓에서 한 줄 읽기 → `ServerMsg`로 변환. PING은 PONG을 sendQueue에 넣고, 다른 메시지는 `invokeLater`로 EDT에 넘김 | 소켓 입력, sendQueue (넣기만) |

## 지켜야 할 것

- **로비 상태와 화면을 바꾸는 건 EDT뿐.** Reader는 직접 고치지 않고 `invokeLater`로 넘긴다. 그래서 `LobbyState`에 락이 없다
- **EDT에서 소켓을 다루지 않는다.** 연결은 `main`에서, 쓰기는 Writer에서, 읽기는 Reader에서 한다. EDT가 기다리면 화면이 멈춘다
- **`Client`는 Swing을 모른다.** 받은 메시지는 `ClientFrontController`가 EDT로 넘긴 뒤 ScreenRouter를 통해 현재 화면 컨트롤러에 전달한다
- **연결은 넘겨받은 쪽이 닫는다.** `main`은 만들어 넘기기만 하고, 창을 닫을 때 `ClientFrontController`가 `close()`를 부른다

## 다시 그리기

```bash
python docs/thread-diagram/v2/overview.py
python docs/thread-diagram/v2/detail.py
python docs/thread-diagram/v2/server.py
```

공통 창과 화면별 컨트롤러의 책임은 [클라이언트 구조](../../client-structure.md#의존-규칙)를 따른다.
