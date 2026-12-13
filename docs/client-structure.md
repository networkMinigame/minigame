# 클라이언트 패키지 구조

클라이언트는 화면별로 먼저 나누고, 화면 안에서 Model·View·Controller로 나눈다. 미니게임 화면이 붙으면 `lobby/`와 같은 모양으로 `client/<화면>/{model,view,controller}`를 하나 더 만든다. 스레드와 큐 규칙은 [스레드 구조도 v2](thread-diagram/v2/README.md)를 따른다.

```mermaid
flowchart TB
    subgraph client["client · 진입점"]
        ClientMain
        NamePrompt
    end

    subgraph screens["client.controller · 화면 공용"]
        ClientFrontController
        ScreenController
        ReconnectController
        ScreenRouter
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
    ScreenRouter --> RoutePhase
    ScreenRouter --> ScreenController
    ClientMain --> DodgeController
    ClientFrontController --> ScreenRouter
    DodgeController -. "implements" .-> ScreenController
    DodgeController --> DodgeState
    DodgeController --> DodgeView
    DodgeView --> DodgeViewport
    ClientMain --> LobbyController
    ClientMain --> ReconnectController
    ReconnectController -- "reconnect" --> Client
    ClientFrontController -- "start·send·close" --> Client
    ClientFrontController -- "pressed()" --> ArrowKeys
    LobbyController -. "implements" .-> ScreenController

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
- **ClientMain**은 로비와 경기 화면 생성 함수로 ScreenRouter를 만들고 ClientFrontController에 주입한다. LOAD_GAME에 게임 종류가 없으므로 경기 생성 함수는 하나다. 게임 종류를 프로토콜에 추가하면 게임별 생성 함수 등록으로 확장한다.
- **ScreenRouter**는 현재 화면과 RoutePhase(LOBBY·LOADING·GAME)를 보관한다. 메시지·프레임·입력은 현재 화면에만 전달하고, 화면을 교체할 때 이전 화면을 비활성화한다. 서버 메시지 처리 결과로 현재 화면을 반환해 Front가 창 변경을 반영하게 한다. Front나 창을 참조하지 않는다.
- **ClientFrontController**는 창·연결 종료·공용 타이머를 관리한다. 서버 메시지를 EDT로 넘겨 주입받은 ScreenRouter에 전달하고, 반환된 화면이 바뀌었으면 창 내용을 교체한다. 입장 거절·연결 끊김·창 닫힘은 공통으로 처리한다. 재접속 안내와 작업 스레드의 연결 시도·성공 후 시작 콜백은 ReconnectController가 담당한다.
- **화면 Controller**는 자기 화면의 Model·View와 입력을 다룬다. `LobbyController`는 전송 함수만 받아 로비 이동과 메시지를 처리하고, `LEFT`도 로비 상태에 반영한다. 화면 교체·연결 종료 시 `deactivate`로 입력 UI를 비활성화한다. LobbyController와 LobbyView는 로비만 다룬다. DodgeController는 START의 참가자와 LEFT를 DodgeState에 반영하며, DodgeView는 전달받은 조회 함수와 사전 로딩한 에셋으로 그린다. 경기 이동 입력은 후속 이슈에서 연결한다.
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

- LOAD_GAME을 받으면 ScreenRouter가 주입받은 생성 함수로 경기 화면을 준비하고 현재 화면을 교체한 뒤 같은 loadingId의 LOAD_COMPLETE를 보낸다. 준비에 실패하면 원인을 ERROR로 기록하고 완료를 보내지 않는다.
- START는 준비한 경기 화면에만 전달한다. DodgeController가 서버의 실제 닉네임·색상·5×5 논리 좌표를 반영하며 중복 START로 참가자를 다시 만들지 않는다.
- 로딩 중에는 입력 전송을 중단한다. 경기 화면으로 전환한 뒤에는 이전 로비에 메시지·프레임·입력을 전달하지 않으며, 경기 컨트롤러도 로비 MOVE를 보내지 않는다.
- 현재 loadingId의 LOADING_CANCELLED만 로비 복귀를 수행한다. 로딩 중 받은 LEFT를 로비에도 반영하고 로비 입력을 재개한다. 종료·재접속은 기존 공통 수명주기를 따른다.
- DodgeViewport는 배경 비율을 유지하고 그 안의 중앙 정사각형에 논리 좌표를 변환한다. View는 상태 조회와 그리기만 하고 파일·소켓을 다루지 않는다.

RoutePhase는 LOAD_GAME에서 LOBBY → LOADING, START에서 LOADING → GAME, 현재 로딩 취소에서 LOADING → LOBBY로 바뀐다. 경기 종료 후 GAME → LOBBY는 종료 메시지를 정의하는 후속 이슈에서 연결한다.
