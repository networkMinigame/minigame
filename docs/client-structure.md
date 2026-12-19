# 클라이언트 구조

Main은 에셋과 화면 생성 방법을 준비하고, Front는 공통 요청 입구, Router는 화면 선택·전환을 맡는다. 화면별 코드는 Model·View·Controller로 나눈다. 스레드·큐 규칙은 [현재 스레드 구조도](thread-diagram/v2/README.md)를 따른다.

```mermaid
flowchart TD
    Main[ClientMain] --> Front[ClientFrontController]
    Main -->|화면 생성 Map · 이번 경기 종류| Router[ScreenRouter]
    Front -->|start · send · close| Client[Client · 네트워크]
    Front -->|메시지 · 프레임 · 입력| Router
    Router -. 화면 변경 알림 .-> Front
    Router --> Screen[현재 ScreenController]
    Lobby[LobbyController] -. implements .-> Screen
    Dodge[DodgeController] -. implements .-> Screen
    Train[TrainController] -. implements .-> Screen
    Lobby --> LobbyState
    Lobby --> LobbyView
    Dodge --> DodgeState
    Dodge --> DodgeView
    DodgeView --> DodgeViewport
    Train --> TrainState
    Train --> TrainView
```

실선은 사용·호출 방향이고, implements 점선은 구현 관계다. 화면 변경 알림 점선은 Front가 등록한 콜백이다. Router는 Front나 창을 참조하지 않는다.

## 역할과 의존 방향

- **ClientMain**은 main 스레드에서 로비·경기 에셋을 읽고 서버에 연결한다. EDT에서는 화면 생성 함수를 Map에 등록하고 Router와 Front를 연결해 실행한다. 로비 화면은 먼저 하나 만들어 로비 생성 함수가 그 인스턴스를 돌려주게 하고, 두 경기 화면의 생성 함수는 그 로비에서 WELCOME으로 받은 내 playerId를 읽는다. 실제 화면 생성 함수는 사전 로딩한 에셋을 사용하므로 파일을 다시 읽지 않는다.
- **ClientFrontController**는 Client의 메시지·종료 콜백을 등록하고 EDT로 넘긴다. 창·키 수집·공용 타이머·JOIN 전송·거절 안내·연결 종료를 관리한다. 화면별 요청은 Router에 전달하고 화면 변경 알림을 받으면 창 내용을 교체한다. 재접속 작업은 ReconnectController에 맡긴다.
- **ScreenRouter**는 주입받은 Map에서 화면 생성 함수를 찾아 현재 화면을 선택하고 RoutePhase를 관리한다. 메시지·프레임·입력은 현재 ScreenController에 넘긴다. 경기와 결과 화면에서 받은 LEFT는 로비 명단에도 반영한다. Client·JFrame·Timer에 직접 의존하지 않는다.
- **화면 Controller**는 ScreenController를 구현하며 자기 화면의 상태·입력·View만 관리한다. 교체·종료 시 deactivate로 입력 UI를 비활성화한다.
- **Model**은 Swing·AWT·View·Controller·network에 의존하지 않는다. **View**는 Controller가 전달한 조회 함수로 상태를 읽어 그리며 Model을 변경하지 않는다.
- **network**는 화면과 Swing을 모른다. 실제 소켓 읽기·쓰기는 Reader·Writer가 담당한다.

## 소리 재생

ClientMain은 시작 스레드에서 [음원](audio-assets.md)을 한 번 읽는다. 재접속할 때는 재생을 멈추고 같은 재생기를 새 창에 넘긴다. 마지막 창을 닫을 때만 음원을 해제한다. Esc로 연 종료 확인 창에서 소리 상태를 확인하고 배경음악과 효과음을 함께 켜거나 끈다. M 키는 창을 열지 않고도 쓸 수 있다.

ScreenRouter가 EDT에서 WELCOME을 처리하면 로비 곡을 재생한다. 로딩과 결과 화면으로 전환할 때는 이전 소리를 멈추고, START를 받아 실제 경기를 시작할 때 LOAD_GAME의 종류에 맞는 곡을 재생한다. 로딩 취소나 결과 후 로비 복귀 시에는 로비 곡을 다시 재생한다.

로비 버튼을 누르면 클릭음이 바로 난다. 준비음과 취소음은 첫 READY_STATE로 동기화한 뒤 내 준비 여부가 달라질 때만 난다. 시작음은 유효한 START를 처리할 때, 승리음은 GAME_RESULT에서 내 순위가 1등일 때 공동 1등을 포함해 한 번만 재생한다.

돌진 피하기에서는 직전 강아지 목록과 새 목록을 비교해 새로 예고하거나 돌진하는 강아지가 여러 마리여도 단계별로 한 번만 알린다. 내 목숨이 줄어들면 피격음이 나고 마지막 목숨을 잃으면 탈락음만 난다. 탈락 직후 결과 화면으로 넘어가면 탈락음만 끝까지 재생한다.

열차 문은 START를 반영할 때 한 번 울린다. 내 카운트가 실제로 변하면 증가·감소 방향에 맞는 소리를 낸다. 열차의 종료음은 서버 결과를 받은 뒤에 울리고, 1등이면 종료음이 끝난 뒤 승리음을 이어서 재생한다. 음소거하거나 다른 화면으로 넘어가면 예약한 소리도 취소한다.

## 에셋과 화면 등록

ClientMain은 이름 입력 뒤 CatAssets, LobbyAssetLoader, DodgeAssetLoader, TrainAssets, QuitDialogAssets와 로딩 배경으로 ClientAssets를 준비한다. 고양이 그림은 CatAssets 한 벌을 로비와 모든 경기 화면이 함께 쓴다. 재접속할 때도 같은 에셋 묶음을 사용한다.

ClientMain은 로비 화면, 로딩 화면 생성 함수(`Supplier<LoadingScreen>`), 게임별 화면 생성 함수(`EnumMap<MiniGameType, Supplier<ScreenController>>`)를 Router에 전달한다. Router는 로비 화면을 보관해 취소 시 복귀한다. 로딩 화면과 게임 화면은 회차마다 새로 생성한다. Router는 `LoadingScreen`의 튜토리얼 완료 알림을 받아 현재 회차의 LOAD_COMPLETE를 한 번 전송한다.

미니게임 종류는 서버가 골라 LOAD_GAME의 `gameType`에 싣는다. Router는 그 값으로 경기 화면 생성 함수를 찾을 뿐이고 DodgeController 생성 코드나 DODGE 분기가 없다.

## 로딩·시작·취소

- LOAD_GAME을 받으면 로딩 화면을 띄우고 `gameType`에 맞는 경기 화면을 준비한다. 2초 로딩 표시와 화면 준비가 끝나면 해당 경기의 튜토리얼 이미지를 5초 동안 보여 준다. 카운트다운이 끝나면 같은 `loadingId`의 LOAD_COMPLETE를 보내며, 전원이 완료하면 서버가 START를 보낸다.
- START는 준비된 경기 화면에 한 번만 전달한 뒤 로딩 화면과 교체한다. DodgeController가 서버의 닉네임·색상·시작 좌표를 반영한 상태로 처음 그려진다.
- LOADING에서는 빈 키 입력으로 프레임을 갱신하고 입력 메시지 전송을 막는다. 로딩 중 LEFT는 로딩 화면에 전달하고 취소에 대비해 보관한다. 서버가 로딩 중 퇴장을 취소로 처리하고 경기 참가자는 START 명단으로 정하므로 준비한 경기 화면에는 전달하지 않는다.
- 현재 loadingId의 LOADING_CANCELLED는 로비로 복귀하고 보관한 LEFT를 로비에 반영한 뒤 로비 입력을 재개한다.
- 화면 생성 실패는 걸린 시간과 함께 ERROR로 기록하며 LOAD_COMPLETE를 보내지 않는다. 로딩 화면에 머물다 서버의 로딩 시간 초과 취소로 로비에 돌아간다. 중복·이전 LOAD_GAME, 준비 화면 없는 START, 다른 loadingId의 취소는 무시한다.
- RoutePhase는 LOAD_GAME에서 LOBBY → LOADING, START에서 LOADING → GAME, 로딩 취소에서 LOADING → LOBBY로 바뀐다. GAME_RESULT로 GAME → RESULT, LOBBY_RETURNED로 RESULT → LOBBY가 된다. 다음 경기가 이어지면 RESULT → LOADING으로 전환한다.
- 경기 좌표 계산은 서버가 담당하고 클라이언트는 좌표나 playerId를 입력 메시지에 넣지 않는다.
- START 이후 DodgeController와 TrainController는 공용 입력 전송 타이머가 전달한 방향 집합이 직전 전송과 다를 때만 GAME_MOVE_INPUT을 보낸다. 모든 방향키를 떼거나 창이 포커스를 잃으면 다음 전송 주기에 빈 집합을 보내고, 이동 중 화면이 비활성화되면 즉시 빈 집합을 전송 큐에 넣는다.
- ScreenRouter는 GAME_MOVE_STATE를 다른 일반 메시지와 같이 현재 화면에 전달한다. 경기 화면 Controller가 이동 상태를 반영하고 로비와 로딩 화면은 이 메시지를 무시한다.
- DodgeState는 START의 참가자 ID·이름·색상과 시작 위치를 저장한다. 처음에는 아래를 보고, 이후에는 EDT에서 본인을 포함한 각 참가자의 좌표와 방향을 서버 값으로 갱신한다. LEFT를 받으면 해당 참가자를 명단에서 제거하고, 이동 상태는 명단에 있는 ID에만 반영한다. DodgeView는 매 프레임 최신 위치와 방향에 맞는 고양이 그림을 표시한다.
- TrainState는 START의 참가자 ID·배정받은 고양이·시작 위치·명단 순서를 오른쪽을 보는 상태로 저장하고, 이후 서버 좌표가 직전과 다르면 걷는 중으로 표시한다. LEFT와 이동 상태 반영 규칙은 DodgeState와 같다. TrainView는 2×2 칸에 참가자마다 START 순서(왼쪽 위, 오른쪽 위, 왼쪽 아래, 오른쪽 아래)로 그 참가자를 따라가는 객차를 그리고, 참가자 고양이는 DodgeView처럼 ClientMain이 넘긴 로비 고양이 그림으로 그린다. 발밑 원은 내 playerId의 칸에만 그린다. 나간 참가자의 칸과 START 전 화면은 배경만 그린다. TrainState는 [TRAIN_PASSENGERS](thread-diagram/v2/server.md#열차-승객-배치)의 참가자별 승객을 담고, TrainView는 칸마다 그 참가자의 승객을 깊이 y가 작은 것부터 그린다. 승객 배치를 받기 전에는 승객 없이 그린다.
- ArrowKeys는 방향키를 새로 누른 순서를 기록한다. 키를 떼기 전의 자동 반복은 무시하고 화면이 바뀌거나 창이 포커스를 잃으면 기록을 비운다. START 이후 TrainController는 프레임마다 ↑·↓를 누른 순서대로 승객 수에 반영한다. 0 아래로 내려가지 않으며 값이 바뀐 프레임에만 [TRAIN_COUNT](thread-diagram/v2/server.md#계약)를 보낸다. TrainView는 칸 배치와 객차 레이어를 관리하고 플레이어와 발밑 표시, 내 칸 오른쪽 위의 카운터, 화면 위쪽 가운데의 타이머는 각각 전용 렌더러에 맡긴다.
- 열차 경기의 GAME_RESULT도 ScreenRouter가 기존 ResultController에 넘겨 공통 단상에 표시한다.
- 경기 중과 결과 화면에서 LEFT를 받으면 ClientFrontController가 퇴장 안내를 잠시 표시한다.
- DodgeViewport는 배경 비율을 유지하고 중앙 정사각형에 5×5 경기 좌표를 변환한다. View는 파일·소켓을 다루지 않는다.
- ScreenRouter는 [DOG_WAVE_STATE](thread-diagram/v2/server.md#돌진-피하기-강아지-상태)를 공통 경로로 현재 화면에 전달한다. 로비와 로딩 화면은 이 메시지를 무시한다. DodgeController는 EDT에서 현재 경기의 강아지 목록을 통째로 교체한다. DodgeView는 경기장 배경 위에 서버와 같은 칸 좌표로 5×5 격자를 그린다. DogWaveRenderer는 대기 중에는 출발선에 강아지만 표시하고 돌진 중에는 서버 좌표에 달리는 강아지를 그린다. 고양이는 강아지 위에 그린다. 새 경기 화면은 빈 목록으로 시작한다.

## 화면별 코드 구성

화면별 패키지 안에서 Model·View·Controller를 나누며, 화면 진입 클래스에 View·Controller 접미사를 붙인다. 플레이어 상태처럼 담는 내용이 명확한 모델에는 접미사를 반복하지 않는다.

LobbyView는 LobbyState 대신 Controller가 전달한 state::findAll로 플레이어 목록만 읽는다. LobbyState의 공개 변경 메서드는 EDT에서만 호출한다. 로비에서는 고양이와 이름표가 화면 안에 보이는 범위로 이동하고, 가장자리의 대각선 입력은 움직일 수 있는 축을 따라간다.
