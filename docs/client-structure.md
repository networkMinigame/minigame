# 클라이언트 구조

클라이언트는 화면별로 먼저 나누고(`client/<화면>/`), 화면 안에서 Model·View·Controller로 나눈다. 스레드와 큐 규칙은 [스레드 구조도 v2](thread-diagram/v2/README.md)를 따른다.

```mermaid
flowchart TD
    Main[ClientMain] --> Front[ClientFrontController]
    Main --> Router[ScreenRouter]
    Front -- "start·send·close" --> Client[Client<br/>네트워크]
    Front -- "메시지·프레임·입력" --> Router
    Router -. "화면 변경 알림" .-> Front
    Router --> Lobby[LobbyController]
    Router --> Dodge[DodgeController]
    Lobby --> LobbyState
    Lobby --> LobbyView
    Dodge --> DodgeState
    Dodge --> DodgeView
```

화살표는 "부른다"는 뜻이고, 점선은 콜백이다. ClientFrontController가 입구로서 창·타이머·네트워크를 갖고, 받은 메시지와 입력을 ScreenRouter에 넘긴다. ScreenRouter는 현재 화면(로비 또는 경기)에 전달하고, 화면이 바뀌면 Front에 알린다.

## 규칙

- **Front가 입구, Router는 화면 선택만 한다.** Router는 `Client`와 창을 모른다. LOAD_COMPLETE는 주입받은 `send` 함수로 보내고, 화면 변경은 Front가 `setScreenChangeListener`로 등록한 콜백으로 알린다. ClientMain이 Router를 먼저 만들어 Front에 주입하므로 콜백은 생성자 대신 등록 메서드로 받는다.
- **Router는 화면을 `ScreenController` 인터페이스로만 안다.** 로비와 경기 Controller를 같은 방식으로 부르고, 화면 교체·연결 종료 때 `deactivate`로 입력 UI를 끈다.
- **Model**은 Swing·View·Controller·network를 import하지 않는다. 그래서 창 없이 단위 테스트할 수 있다.
- **View**는 Model을 읽기만 한다. `LobbyView`는 `LobbyState` 대신 `Supplier<List<Player>>`를 받는다. `LobbyState`의 상태 변경 메서드가 패키지 분리로 `public`이 돼서, View가 상태를 바꿀 수 없게 의존을 좁혔다.
- **network**는 화면을 모른다. 밖에서 쓰는 것은 `Client`의 `start`·`send`·`close`·`reconnect`뿐이다.

## 화면 전환

- **RoutePhase:** LOAD_GAME에서 LOBBY → LOADING, START에서 LOADING → GAME, 현재 로딩 취소에서 LOADING → LOBBY. GAME → LOBBY는 경기 종료 메시지를 정의하는 후속 이슈에서 연결한다.
- **경기 화면 생성 함수는 하나다.** LOAD_GAME에 게임 종류가 없어서다. 게임 종류가 생기면 게임별 생성 함수 등록으로 넓힌다.
- **LOADING 동안**에는 입력 메시지를 보내지 않는다. 받은 LEFT는 보관했다가 취소 시 로비에도 반영한다.
- **준비 실패**(생성 함수 예외) 시 LOAD_COMPLETE를 보내지 않는다. 이전 회차·중복 LOAD_GAME, 준비 화면이 없는 START, 현재 loadingId가 아닌 LOADING_CANCELLED는 무시한다.

## 에셋 로딩

ClientMain이 서버에 연결하기 전에 로비·경기 에셋을 한 번 읽어 둔다. 재접속해도 같은 에셋을 새 창에 넘겨 파일을 다시 읽지 않고, LOAD_GAME 처리 중에도 파일을 읽지 않는다.

## 정한 것과 이유

- **화면 → MVC 순서로 나눈다.** `model/lobby`처럼 MVC를 먼저 나누면 화면 하나를 고칠 때 디렉터리 세 곳을 오가야 한다.
- **화면 진입 클래스에만 `View`·`Controller` 접미사를 붙인다.** `PlayerModel`처럼 패키지 이름을 반복하는 접미사는 붙이지 않는다.
- **클라이언트 핸들러는 공통 부모 없이 각자 `Runnable`을 구현한다.** 구현이 두 개뿐이라 추상 클래스(옛 `ClientHandler`)를 없앴다.
- **로비 안에서는 지형을 자유롭게 가로지른다.** 고양이와 이름표가 화면 안에 보이도록 발밑 중심의 이동 범위를 정한다.
