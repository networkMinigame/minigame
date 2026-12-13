# 클라이언트 패키지 구조

클라이언트는 화면별로 먼저 나누고, 화면 안에서 Model·View·Controller로 나눈다. 미니게임 화면이 붙으면 `lobby/`와 같은 모양으로 `client/<화면>/{model,view,controller}`를 하나 더 만든다. 스레드와 큐 규칙은 [스레드 구조도 v2](thread-diagram/v2/README.md)를 따른다.

```mermaid
flowchart TB
    subgraph client["client · 진입점"]
        ClientMain
        NamePrompt
    end

    subgraph screens["client.controller · 화면 공용"]
        ScreenRouter
        RoutePhase
        ScreenController
        ScreenWindow
        ClientFrontController
        ReconnectController
    end

    subgraph input["client.input · 화면 공용"]
        ArrowKeys
    end

    subgraph lobby["client.lobby · 로비 화면"]
        direction TB
        subgraph controller["controller"]
            LobbyController
            MoveSender
        end
        subgraph view["view"]
            LobbyView
            LobbyStyle
            subgraph assets["view.assets"]
                LobbyAssetLoader
                LobbyAssets
            end
        end
        subgraph model["model · Swing·View·네트워크 모름"]
            LobbyState
            LobbyMovement
            Player
        end
    end

    subgraph dodge["client.dodge · 돌진 경기 화면"]
        DodgeController
        DodgeState
        DodgeView
        DodgeViewport
    end

    subgraph network["client.network · 화면 공용"]
        Client
        ReadHandler
        WriteHandler
    end

    ClientMain --> NamePrompt
    ClientMain --> LobbyAssetLoader
    ClientMain --> Client
    ClientMain --> ClientFrontController
    ClientMain --> ScreenRouter
    ClientMain --> ReconnectController
    ClientMain --> LobbyController
    ClientMain --> DodgeController

    ScreenRouter --> RoutePhase
    ScreenRouter --> ScreenController
    ScreenRouter --> ScreenWindow
    ScreenRouter -- "start·send" --> Client
    ClientFrontController -. "implements" .-> ScreenWindow
    ClientFrontController -- "close" --> Client
    ClientFrontController -- "pressed()" --> ArrowKeys
    ReconnectController -- "reconnect" --> Client

    LobbyController -. "implements" .-> ScreenController
    DodgeController -. "implements" .-> ScreenController
    DodgeController --> DodgeState
    DodgeController --> DodgeView
    DodgeView --> DodgeViewport

    LobbyController --> LobbyView
    LobbyController --> LobbyState
    LobbyController --> LobbyMovement
    LobbyController --> MoveSender

    LobbyView -- "읽기만" --> Player
    LobbyView --> LobbyAssets
    LobbyView --> LobbyStyle
    MoveSender --> Player
    LobbyState --> Player
    LobbyMovement --> Player

    Client --> ReadHandler
    Client --> WriteHandler
```

화살표는 import해서 쓰는 쪽에서 쓰이는 쪽으로 향한다. `LobbyView`는 `LobbyState`를 import하지 않고, `LobbyController`가 넘긴 `state::findAll`로 `Player` 목록만 받는다.

## 의존 규칙

- **Model**은 Swing·AWT·View·Controller·network를 import하지 않는다. 그래서 창 없이 단위 테스트할 수 있다.
- **View**는 Model을 읽기만 한다. `LobbyView`는 `LobbyState` 대신 `Supplier<List<Player>>`를 받는다. `LobbyState`의 상태 변경 메서드가 패키지 분리로 `public`이 됐기 때문에, View 코드가 상태를 바꿀 수 없게 의존을 좁혔다.
- **ScreenRouter**가 맨 위에서 서버 메시지·프레임 타이머·입력 전송을 받아 현재 화면 Controller에 넘긴다. 창은 `ScreenWindow`로만 다루고 ClientFrontController를 직접 알지 못한다. 구조는 [경기 화면 전환](#경기-화면-전환)을 본다.
- **ClientFrontController**는 `ScreenWindow` 구현체로 창 표시·키 입력 수집·입장 거절·연결 끊김·창 닫힘만 맡는다. ScreenRouter를 import하지 않는다. 재접속 안내는 ReconnectController가 맡는다.
- **화면 Controller**는 `ScreenController`를 구현하고 자기 화면의 Model·View와 입력만 다룬다. 화면 교체·연결 종료 때 `deactivate`로 입력 UI를 끈다.
- **network**는 화면을 모른다. 바깥에 보이는 것은 `Client`의 `start`·`send`·`close`·`reconnect`뿐이고, `ReadHandler`·`WriteHandler`는 패키지 안에서만 보인다.

## 정한 것과 이유

- **화면 → MVC 순서로 나눈다.** `model/lobby`처럼 MVC를 먼저 나누면, 화면 하나를 고칠 때 디렉터리 세 곳을 오가야 한다.
- **로비 안에서는 지형을 자유롭게 가로지른다.** 고양이와 이름표가 화면 안에 보이도록 발밑 중심의 이동 범위를 정한다. 가장자리에서는 대각선 입력 중 움직일 수 있는 축을 따라간다.
- **화면 진입 클래스에만 `View`·`Controller` 접미사를 붙인다.** `PlayerModel`처럼 패키지 이름을 반복하는 접미사는 붙이지 않는다. Model 쪽 중심 클래스는 담는 내용이 드러나도록 `LobbyState`로 둔다.
- **클라이언트 핸들러는 공통 부모 없이 각자 `Runnable`을 구현한다.** 구현이 두 개뿐이라 추상 클래스(옛 `ClientHandler`)를 없앴다. 서버 쪽은 `SessionHandler` 부모를 그대로 쓴다.
- **패키지 밖으로 연 `LobbyState`의 상태 변경 메서드:** `welcome`, `save`, `moveRemote`, `removeByPlayerId`, `stopIdleRemotePlayers`. 모두 EDT에서만 부른다.

## 에셋 로딩

ClientMain은 이름 입력 뒤 main 스레드에서 로비 에셋과 경기 에셋을 한 번 읽고 ClientAssets로 보관한다. 경기장 이미지는 LobbyAssets에서 읽은 객체를 DodgeAssetLoader에 전달해 공유한다. 로딩이 끝난 뒤 서버에 연결하고, 재접속 시에도 같은 ClientAssets를 새 창에 넘겨 파일을 다시 읽지 않는다. ClientMain이 경기 화면 생성 함수에 DodgeAssets와 고양이 그림 조회 함수를 담아 전달한다. LOAD_GAME 처리 중에는 파일을 읽지 않는다.

## 경기 화면 전환

```mermaid
flowchart TD
    Main[ClientMain] --> Router[ScreenRouter]
    Main --> Front[ClientFrontController]
    Main --> Lobby[LobbyController]
    Main --> Factory[경기 화면 생성 함수]
    Router -- "창 표시·종료" --> Window[ScreenWindow]
    Front -. implements .-> Window
    Router --> Phase[RoutePhase enum]
    Router --> Lobby
    Router --> Factory
    Router --> Screen[ScreenController]
    Lobby -. implements .-> Screen
    Dodge[DodgeController] -. implements .-> Screen
    Factory --> Dodge
    Lobby --> LobbyState
    Lobby --> LobbyView
    Dodge --> DodgeState
    Dodge --> DodgeView
    DodgeView --> DodgeViewport
```

- **Router → Front 한 방향**: ClientMain이 Front를 만들어 Router에 주입하고 `start`를 부른다. Router가 창을 띄우고, 타이머와 메시지 수신을 시작하고, JOIN을 보낸다. 화면을 바꿀 때는 `showScreen`을 부른다. Front에서 Router로 가는 호출은 창이 닫힐 때 `open`에 넘긴 콜백 하나뿐이다.
- **ScreenWindow 인터페이스**를 둔 이유는 CI가 화면 없는 환경이라 `ScreenRouterTest`에서 `JFrame`을 만들 수 없기 때문이다. 테스트는 가짜 창으로 라우팅만 검증한다.
- **경기 화면 생성 함수**는 `Supplier<ScreenController>` 하나다. LOAD_GAME에 게임 종류가 없어서다. 프로토콜에 게임 종류가 생기면 게임별 생성 함수 등록으로 넓힌다.
- **RoutePhase**: LOAD_GAME에서 LOBBY → LOADING, START에서 LOADING → GAME, 현재 로딩 취소에서 LOADING → LOBBY. GAME → LOBBY는 경기 종료 메시지를 정의하는 후속 이슈에서 연결한다.
- **LOADING 동안**에는 빈 키 입력으로 프레임만 갱신하고 입력 메시지를 보내지 않는다. 받은 LEFT는 보관했다가 취소 시 로비에도 반영한다.
- **준비 실패**(생성 함수 예외) 시 ERROR로 기록하고 LOAD_COMPLETE를 보내지 않는다. 이전 회차·중복 LOAD_GAME, 준비 화면이 없는 START, 현재 loadingId가 아닌 LOADING_CANCELLED는 무시한다.
- **DodgeViewport**는 배경 비율을 유지하고 그 안의 중앙 정사각형에 5×5 논리 좌표를 변환한다.
