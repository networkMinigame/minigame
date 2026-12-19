# minigame

2~4인이 함께하는 실시간 미니게임 파티 게임

https://github.com/user-attachments/assets/854492e1-e28d-4279-b4af-e55181fbe256

한 서버에 모여 미니게임을 플레이하고 경기마다 순위를 확인합니다. 결과 화면이 끝나면 [서버의 진행 규칙](docs/thread-diagram/v2/server.md#이탈-후-진행)에 따라 다음 게임을 시작하거나 로비로 돌아갑니다.

## 기술 스택

- Java 25 / Gradle
- Swing + FlatLaf (클라이언트 화면, 테마·스타일)
- MigLayout (화면 배치)
- TCP 소켓 (`\n`으로 끝나는 한 줄 = 메시지 하나)
- Jackson (JSON 직렬화)

## 시작하기

이 프로젝트는 Java 25와 Gradle Wrapper를 사용합니다. IDE에서 저장소 루트를 Gradle 프로젝트로 열고 실행 JDK를 25로 설정합니다.

1. [ServerMain.java](src/main/java/networkgame/server/ServerMain.java)의 `networkgame.server.ServerMain`을 한 번 실행합니다. 서버는 TCP 12345 포트에서 접속을 기다립니다.
2. 서버를 켜 둔 채 [ClientMain.java](src/main/java/networkgame/client/ClientMain.java)의 `networkgame.client.ClientMain`을 두 번 이상 실행합니다. 같은 PC에서는 기본 주소인 `localhost:12345`로 접속합니다.
3. 각 창에서 서로 다른 이름으로 입장합니다. 방장을 제외한 참가자가 준비 버튼을 누르면 방장이 경기를 시작합니다.
4. 경기 종류에 맞는 튜토리얼과 5초 카운트다운 뒤에 경기가 시작됩니다. 결과 화면 뒤에는 미진행 경기를 로딩하거나 로비로 돌아갑니다.

서버를 먼저 실행한 상태에서 Gradle로 클라이언트를 열 수도 있습니다. 클라이언트마다 별도의 터미널에서 실행합니다.

```powershell
.\gradlew.bat run
```

macOS와 Linux에서는 `./gradlew run`을 사용합니다. 이름 입력을 취소하면 접속하지 않고, 이미 사용 중인 이름으로 입장하면 서버가 거절합니다.

### 빌드와 검증

Windows PowerShell에서는 아래 명령을 사용합니다. GitHub Actions도 포맷 검사와 빌드를 같은 순서로 실행합니다.

```powershell
.\gradlew.bat spotlessCheck
.\gradlew.bat build -x spotlessCheck
```

### 프로토콜 문서

[docs/protocol.html](docs/protocol.html)을 내려받아 브라우저에서 열고 **통신 흐름** 탭을 선택합니다. 메시지 형식과 시퀀스, 예제에 저장된 응답·로그를 확인할 수 있습니다. 예제 입력을 수정하면 브라우저에서 모의 응답을 표시합니다.

## Java 소스 파일 목록

제출 소스 기준 커밋은 `232f18a`이며 Java 파일은 242개입니다. 각 목록에서 패키지를 펼쳐 파일을 열 수 있습니다.

<details>
<summary>게임 본체 (138개)</summary>

**networkgame.client**

[ClientAssets.java](src/main/java/networkgame/client/ClientAssets.java), [ClientMain.java](src/main/java/networkgame/client/ClientMain.java), [NamePrompt.java](src/main/java/networkgame/client/NamePrompt.java)

**networkgame.client.assets**

[ButtonImages.java](src/main/java/networkgame/client/assets/ButtonImages.java), [CatAssets.java](src/main/java/networkgame/client/assets/CatAssets.java), [CatSprites.java](src/main/java/networkgame/client/assets/CatSprites.java), [QuitDialogAssets.java](src/main/java/networkgame/client/assets/QuitDialogAssets.java), [ResourceImages.java](src/main/java/networkgame/client/assets/ResourceImages.java)

**networkgame.client.audio**

[ClipSound.java](src/main/java/networkgame/client/audio/ClipSound.java), [Sound.java](src/main/java/networkgame/client/audio/Sound.java), [SoundPlayer.java](src/main/java/networkgame/client/audio/SoundPlayer.java)

**networkgame.client.controller**

[ClientFrontController.java](src/main/java/networkgame/client/controller/ClientFrontController.java), [LoadingScreen.java](src/main/java/networkgame/client/controller/LoadingScreen.java), [PendingLoad.java](src/main/java/networkgame/client/controller/PendingLoad.java), [ReconnectController.java](src/main/java/networkgame/client/controller/ReconnectController.java), [ResultAudio.java](src/main/java/networkgame/client/controller/ResultAudio.java), [RoutePhase.java](src/main/java/networkgame/client/controller/RoutePhase.java), [ScreenController.java](src/main/java/networkgame/client/controller/ScreenController.java), [ScreenRouter.java](src/main/java/networkgame/client/controller/ScreenRouter.java)

**networkgame.client.input**

[ArrowKeyBindings.java](src/main/java/networkgame/client/input/ArrowKeyBindings.java), [ArrowKeys.java](src/main/java/networkgame/client/input/ArrowKeys.java), [GameMoveSender.java](src/main/java/networkgame/client/input/GameMoveSender.java)

**networkgame.client.network**

[Client.java](src/main/java/networkgame/client/network/Client.java), [ReadHandler.java](src/main/java/networkgame/client/network/ReadHandler.java), [WriteHandler.java](src/main/java/networkgame/client/network/WriteHandler.java)

**networkgame.client.screen.dodge.controller**

[DodgeController.java](src/main/java/networkgame/client/screen/dodge/controller/DodgeController.java)

**networkgame.client.screen.dodge.model**

[DodgePlayer.java](src/main/java/networkgame/client/screen/dodge/model/DodgePlayer.java), [DodgeState.java](src/main/java/networkgame/client/screen/dodge/model/DodgeState.java)

**networkgame.client.screen.dodge.view**

[DodgeLivesPanel.java](src/main/java/networkgame/client/screen/dodge/view/DodgeLivesPanel.java), [DodgeLivesRenderer.java](src/main/java/networkgame/client/screen/dodge/view/DodgeLivesRenderer.java), [DodgeView.java](src/main/java/networkgame/client/screen/dodge/view/DodgeView.java), [DodgeViewport.java](src/main/java/networkgame/client/screen/dodge/view/DodgeViewport.java), [DogWaveRenderer.java](src/main/java/networkgame/client/screen/dodge/view/DogWaveRenderer.java)

**networkgame.client.screen.dodge.view.assets**

[DodgeAssetLoader.java](src/main/java/networkgame/client/screen/dodge/view/assets/DodgeAssetLoader.java), [DodgeAssets.java](src/main/java/networkgame/client/screen/dodge/view/assets/DodgeAssets.java), [DogSprites.java](src/main/java/networkgame/client/screen/dodge/view/assets/DogSprites.java)

**networkgame.client.screen.loading.controller**

[LoadingController.java](src/main/java/networkgame/client/screen/loading/controller/LoadingController.java)

**networkgame.client.screen.loading.model**

[LoadingProgress.java](src/main/java/networkgame/client/screen/loading/model/LoadingProgress.java)

**networkgame.client.screen.loading.view**

[LoadingBackgroundLayout.java](src/main/java/networkgame/client/screen/loading/view/LoadingBackgroundLayout.java), [LoadingBarLayout.java](src/main/java/networkgame/client/screen/loading/view/LoadingBarLayout.java), [LoadingStageView.java](src/main/java/networkgame/client/screen/loading/view/LoadingStageView.java), [LoadingView.java](src/main/java/networkgame/client/screen/loading/view/LoadingView.java), [TutorialView.java](src/main/java/networkgame/client/screen/loading/view/TutorialView.java)

**networkgame.client.screen.lobby.controller**

[LobbyController.java](src/main/java/networkgame/client/screen/lobby/controller/LobbyController.java), [MoveSender.java](src/main/java/networkgame/client/screen/lobby/controller/MoveSender.java)

**networkgame.client.screen.lobby.model**

[LobbyMovement.java](src/main/java/networkgame/client/screen/lobby/model/LobbyMovement.java), [LobbyState.java](src/main/java/networkgame/client/screen/lobby/model/LobbyState.java), [Player.java](src/main/java/networkgame/client/screen/lobby/model/Player.java)

**networkgame.client.screen.lobby.view**

[LobbyButtons.java](src/main/java/networkgame/client/screen/lobby/view/LobbyButtons.java), [LobbyStyle.java](src/main/java/networkgame/client/screen/lobby/view/LobbyStyle.java), [LobbyView.java](src/main/java/networkgame/client/screen/lobby/view/LobbyView.java), [LobbyViewport.java](src/main/java/networkgame/client/screen/lobby/view/LobbyViewport.java), [ReadyCheckMark.java](src/main/java/networkgame/client/screen/lobby/view/ReadyCheckMark.java)

**networkgame.client.screen.lobby.view.assets**

[LobbyAssetLoader.java](src/main/java/networkgame/client/screen/lobby/view/assets/LobbyAssetLoader.java), [LobbyAssets.java](src/main/java/networkgame/client/screen/lobby/view/assets/LobbyAssets.java)

**networkgame.client.screen.result.controller**

[ResultController.java](src/main/java/networkgame/client/screen/result/controller/ResultController.java)

**networkgame.client.screen.result.model**

[ResultEntry.java](src/main/java/networkgame/client/screen/result/model/ResultEntry.java)

**networkgame.client.screen.result.view**

[ResultPodium.java](src/main/java/networkgame/client/screen/result/view/ResultPodium.java), [ResultView.java](src/main/java/networkgame/client/screen/result/view/ResultView.java)

**networkgame.client.screen.train.controller**

[TrainController.java](src/main/java/networkgame/client/screen/train/controller/TrainController.java)

**networkgame.client.screen.train.model**

[TrainPlayer.java](src/main/java/networkgame/client/screen/train/model/TrainPlayer.java), [TrainState.java](src/main/java/networkgame/client/screen/train/model/TrainState.java)

**networkgame.client.screen.train.view**

[CarriageLayer.java](src/main/java/networkgame/client/screen/train/view/CarriageLayer.java), [CatSpriteLookup.java](src/main/java/networkgame/client/screen/train/view/CatSpriteLookup.java), [PassengerDrawOrder.java](src/main/java/networkgame/client/screen/train/view/PassengerDrawOrder.java), [TrainCamera.java](src/main/java/networkgame/client/screen/train/view/TrainCamera.java), [TrainCounterRenderer.java](src/main/java/networkgame/client/screen/train/view/TrainCounterRenderer.java), [TrainNumberRenderer.java](src/main/java/networkgame/client/screen/train/view/TrainNumberRenderer.java), [TrainPlayerRenderer.java](src/main/java/networkgame/client/screen/train/view/TrainPlayerRenderer.java), [TrainSpriteRenderer.java](src/main/java/networkgame/client/screen/train/view/TrainSpriteRenderer.java), [TrainTimerRenderer.java](src/main/java/networkgame/client/screen/train/view/TrainTimerRenderer.java), [TrainView.java](src/main/java/networkgame/client/screen/train/view/TrainView.java)

**networkgame.client.screen.train.view.assets**

[TrainAssets.java](src/main/java/networkgame/client/screen/train/view/assets/TrainAssets.java)

**networkgame.client.view**

[DepartureNotice.java](src/main/java/networkgame/client/view/DepartureNotice.java), [FullScreenWindow.java](src/main/java/networkgame/client/view/FullScreenWindow.java), [ImageButtons.java](src/main/java/networkgame/client/view/ImageButtons.java), [MuteButton.java](src/main/java/networkgame/client/view/MuteButton.java), [QuitDialog.java](src/main/java/networkgame/client/view/QuitDialog.java), [StaticBackground.java](src/main/java/networkgame/client/view/StaticBackground.java)

**networkgame.game**

[MiniGame.java](src/main/java/networkgame/game/MiniGame.java), [MiniGameFactory.java](src/main/java/networkgame/game/MiniGameFactory.java)

**networkgame.game.dodge**

[DodgeArena.java](src/main/java/networkgame/game/dodge/DodgeArena.java), [DodgeHealth.java](src/main/java/networkgame/game/dodge/DodgeHealth.java), [DodgeMatch.java](src/main/java/networkgame/game/dodge/DodgeMatch.java), [DodgeStandings.java](src/main/java/networkgame/game/dodge/DodgeStandings.java), [DogCharge.java](src/main/java/networkgame/game/dodge/DogCharge.java), [DogCollision.java](src/main/java/networkgame/game/dodge/DogCollision.java), [DogWaves.java](src/main/java/networkgame/game/dodge/DogWaves.java), [PlayerMotion.java](src/main/java/networkgame/game/dodge/PlayerMotion.java), [PlayerStep.java](src/main/java/networkgame/game/dodge/PlayerStep.java)

**networkgame.game.train**

[TrainMatch.java](src/main/java/networkgame/game/train/TrainMatch.java), [TrainStandings.java](src/main/java/networkgame/game/train/TrainStandings.java)

**networkgame.game.train.carriage**

[PassengerPlace.java](src/main/java/networkgame/game/train/carriage/PassengerPlace.java), [PassengerSpot.java](src/main/java/networkgame/game/train/carriage/PassengerSpot.java), [PlaceArea.java](src/main/java/networkgame/game/train/carriage/PlaceArea.java), [TrainCarriage.java](src/main/java/networkgame/game/train/carriage/TrainCarriage.java), [TrainPerspective.java](src/main/java/networkgame/game/train/carriage/TrainPerspective.java)

**networkgame.game.train.passenger**

[Passenger.java](src/main/java/networkgame/game/train/passenger/Passenger.java), [PassengerGenerator.java](src/main/java/networkgame/game/train/passenger/PassengerGenerator.java), [SpotPicker.java](src/main/java/networkgame/game/train/passenger/SpotPicker.java)

**networkgame.game.train.rules**

[TrainRules.java](src/main/java/networkgame/game/train/rules/TrainRules.java)

**networkgame.lobby**

[LobbyWalkArea.java](src/main/java/networkgame/lobby/LobbyWalkArea.java)

**networkgame.protocol**

[ClientMsg.java](src/main/java/networkgame/protocol/ClientMsg.java), [Direction.java](src/main/java/networkgame/protocol/Direction.java), [DogState.java](src/main/java/networkgame/protocol/DogState.java), [GamePlayerInfo.java](src/main/java/networkgame/protocol/GamePlayerInfo.java), [GamePlayerState.java](src/main/java/networkgame/protocol/GamePlayerState.java), [GameStanding.java](src/main/java/networkgame/protocol/GameStanding.java), [LoadingTiming.java](src/main/java/networkgame/protocol/LoadingTiming.java), [MessageCodec.java](src/main/java/networkgame/protocol/MessageCodec.java), [MiniGameType.java](src/main/java/networkgame/protocol/MiniGameType.java), [PassengerState.java](src/main/java/networkgame/protocol/PassengerState.java), [PlayerInfo.java](src/main/java/networkgame/protocol/PlayerInfo.java), [PlayerPassengers.java](src/main/java/networkgame/protocol/PlayerPassengers.java), [RejectReason.java](src/main/java/networkgame/protocol/RejectReason.java), [ServerMsg.java](src/main/java/networkgame/protocol/ServerMsg.java)

**networkgame.server**

[DispatcherLoop.java](src/main/java/networkgame/server/DispatcherLoop.java), [Server.java](src/main/java/networkgame/server/Server.java), [ServerMain.java](src/main/java/networkgame/server/ServerMain.java)

**networkgame.server.game**

[GameManager.java](src/main/java/networkgame/server/game/GameManager.java), [GamePhase.java](src/main/java/networkgame/server/game/GamePhase.java), [GameProgress.java](src/main/java/networkgame/server/game/GameProgress.java), [LoadingRound.java](src/main/java/networkgame/server/game/LoadingRound.java), [MatchRunner.java](src/main/java/networkgame/server/game/MatchRunner.java)

**networkgame.server.lobby**

[Lobby.java](src/main/java/networkgame/server/lobby/Lobby.java), [LobbyHostAndReady.java](src/main/java/networkgame/server/lobby/LobbyHostAndReady.java), [PlayerManager.java](src/main/java/networkgame/server/lobby/PlayerManager.java)

**networkgame.server.session**

[Heartbeat.java](src/main/java/networkgame/server/session/Heartbeat.java), [Outbound.java](src/main/java/networkgame/server/session/Outbound.java), [ReadHandler.java](src/main/java/networkgame/server/session/ReadHandler.java), [Session.java](src/main/java/networkgame/server/session/Session.java), [SessionHandler.java](src/main/java/networkgame/server/session/SessionHandler.java), [SessionManager.java](src/main/java/networkgame/server/session/SessionManager.java), [WriteHandler.java](src/main/java/networkgame/server/session/WriteHandler.java)

**networkgame.util**

[MessageLog.java](src/main/java/networkgame/util/MessageLog.java), [ThreadIdConverter.java](src/main/java/networkgame/util/ThreadIdConverter.java), [Utf8LineReader.java](src/main/java/networkgame/util/Utf8LineReader.java), [Utf8LineWriter.java](src/main/java/networkgame/util/Utf8LineWriter.java)

</details>

<details>
<summary>자동 테스트 (104개)</summary>

**networkgame.client**

[ClientAudioTest.java](src/test/java/networkgame/client/ClientAudioTest.java), [ClientMainTest.java](src/test/java/networkgame/client/ClientMainTest.java)

**networkgame.client.assets**

[CatAssetsTest.java](src/test/java/networkgame/client/assets/CatAssetsTest.java), [CatSpritesTest.java](src/test/java/networkgame/client/assets/CatSpritesTest.java)

**networkgame.client.audio**

[ClipSoundTest.java](src/test/java/networkgame/client/audio/ClipSoundTest.java), [RecordingAudio.java](src/test/java/networkgame/client/audio/RecordingAudio.java), [SoundPlayerTest.java](src/test/java/networkgame/client/audio/SoundPlayerTest.java)

**networkgame.client.controller**

[ClientFrontControllerTest.java](src/test/java/networkgame/client/controller/ClientFrontControllerTest.java), [ReconnectControllerTest.java](src/test/java/networkgame/client/controller/ReconnectControllerTest.java), [ScreenRouterTest.java](src/test/java/networkgame/client/controller/ScreenRouterTest.java)

**networkgame.client.input**

[ArrowKeyBindingsTest.java](src/test/java/networkgame/client/input/ArrowKeyBindingsTest.java), [GameMoveSenderTest.java](src/test/java/networkgame/client/input/GameMoveSenderTest.java)

**networkgame.client.network**

[ClientDisconnectTest.java](src/test/java/networkgame/client/network/ClientDisconnectTest.java), [ClientHeartbeatTest.java](src/test/java/networkgame/client/network/ClientHeartbeatTest.java)

**networkgame.client.screen.dodge.controller**

[DodgeControllerTest.java](src/test/java/networkgame/client/screen/dodge/controller/DodgeControllerTest.java), [DodgeScreenIntegrationTest.java](src/test/java/networkgame/client/screen/dodge/controller/DodgeScreenIntegrationTest.java)

**networkgame.client.screen.dodge.model**

[DodgeStateTest.java](src/test/java/networkgame/client/screen/dodge/model/DodgeStateTest.java)

**networkgame.client.screen.dodge.view**

[DodgeHealthSyncTest.java](src/test/java/networkgame/client/screen/dodge/view/DodgeHealthSyncTest.java), [DodgeLivesPanelTest.java](src/test/java/networkgame/client/screen/dodge/view/DodgeLivesPanelTest.java), [DodgeViewTest.java](src/test/java/networkgame/client/screen/dodge/view/DodgeViewTest.java), [DodgeViewportTest.java](src/test/java/networkgame/client/screen/dodge/view/DodgeViewportTest.java)

**networkgame.client.screen.dodge.view.assets**

[DodgeAssetLoaderTest.java](src/test/java/networkgame/client/screen/dodge/view/assets/DodgeAssetLoaderTest.java), [DodgeHealthTestAssets.java](src/test/java/networkgame/client/screen/dodge/view/assets/DodgeHealthTestAssets.java), [DogWaveRenderingTest.java](src/test/java/networkgame/client/screen/dodge/view/assets/DogWaveRenderingTest.java)

**networkgame.client.screen.loading.controller**

[LoadingControllerTest.java](src/test/java/networkgame/client/screen/loading/controller/LoadingControllerTest.java)

**networkgame.client.screen.loading.model**

[LoadingProgressTest.java](src/test/java/networkgame/client/screen/loading/model/LoadingProgressTest.java)

**networkgame.client.screen.loading.view**

[LoadingBackgroundLayoutTest.java](src/test/java/networkgame/client/screen/loading/view/LoadingBackgroundLayoutTest.java), [LoadingBarLayoutTest.java](src/test/java/networkgame/client/screen/loading/view/LoadingBarLayoutTest.java)

**networkgame.client.screen.lobby.controller**

[LobbyControllerTest.java](src/test/java/networkgame/client/screen/lobby/controller/LobbyControllerTest.java), [MoveSenderTest.java](src/test/java/networkgame/client/screen/lobby/controller/MoveSenderTest.java)

**networkgame.client.screen.lobby.model**

[LobbyMovementTest.java](src/test/java/networkgame/client/screen/lobby/model/LobbyMovementTest.java), [LobbyStateTest.java](src/test/java/networkgame/client/screen/lobby/model/LobbyStateTest.java)

**networkgame.client.screen.lobby.view**

[ReadyCheckMarkTest.java](src/test/java/networkgame/client/screen/lobby/view/ReadyCheckMarkTest.java)

**networkgame.client.screen.lobby.view.assets**

[LobbyAssetLoaderTest.java](src/test/java/networkgame/client/screen/lobby/view/assets/LobbyAssetLoaderTest.java)

**networkgame.client.screen.result.view**

[ResultPodiumTest.java](src/test/java/networkgame/client/screen/result/view/ResultPodiumTest.java)

**networkgame.client.screen.train.controller**

[TrainControllerTest.java](src/test/java/networkgame/client/screen/train/controller/TrainControllerTest.java)

**networkgame.client.screen.train.model**

[TrainStateTest.java](src/test/java/networkgame/client/screen/train/model/TrainStateTest.java)

**networkgame.client.screen.train.view**

[CarriageLayerTest.java](src/test/java/networkgame/client/screen/train/view/CarriageLayerTest.java), [PassengerDrawOrderTest.java](src/test/java/networkgame/client/screen/train/view/PassengerDrawOrderTest.java), [TrainCameraTest.java](src/test/java/networkgame/client/screen/train/view/TrainCameraTest.java)

**networkgame.client.view**

[StaticBackgroundTest.java](src/test/java/networkgame/client/view/StaticBackgroundTest.java)

**networkgame.game**

[MiniGameFactoryTest.java](src/test/java/networkgame/game/MiniGameFactoryTest.java)

**networkgame.game.dodge**

[DodgeArenaTest.java](src/test/java/networkgame/game/dodge/DodgeArenaTest.java), [DodgeEliminationTest.java](src/test/java/networkgame/game/dodge/DodgeEliminationTest.java), [DodgeFinishTest.java](src/test/java/networkgame/game/dodge/DodgeFinishTest.java), [DodgeHealthTest.java](src/test/java/networkgame/game/dodge/DodgeHealthTest.java), [DodgeMatchTest.java](src/test/java/networkgame/game/dodge/DodgeMatchTest.java), [DodgeMovementTest.java](src/test/java/networkgame/game/dodge/DodgeMovementTest.java), [DodgePlayerStateTest.java](src/test/java/networkgame/game/dodge/DodgePlayerStateTest.java), [DodgeStandingsTest.java](src/test/java/networkgame/game/dodge/DodgeStandingsTest.java), [DogCollisionTest.java](src/test/java/networkgame/game/dodge/DogCollisionTest.java), [DogTest.java](src/test/java/networkgame/game/dodge/DogTest.java), [DogWavesTest.java](src/test/java/networkgame/game/dodge/DogWavesTest.java)

**networkgame.game.train**

[TrainCountSubmissionTest.java](src/test/java/networkgame/game/train/TrainCountSubmissionTest.java), [TrainMatchTest.java](src/test/java/networkgame/game/train/TrainMatchTest.java), [TrainMovementTest.java](src/test/java/networkgame/game/train/TrainMovementTest.java), [TrainStandingsTest.java](src/test/java/networkgame/game/train/TrainStandingsTest.java), [TrainTimeLimitTest.java](src/test/java/networkgame/game/train/TrainTimeLimitTest.java)

**networkgame.game.train.carriage**

[TrainCarriageTest.java](src/test/java/networkgame/game/train/carriage/TrainCarriageTest.java), [TrainPerspectiveTest.java](src/test/java/networkgame/game/train/carriage/TrainPerspectiveTest.java)

**networkgame.game.train.passenger**

[PassengerGeneratorTest.java](src/test/java/networkgame/game/train/passenger/PassengerGeneratorTest.java)

**networkgame.lobby**

[LobbyWalkAreaTest.java](src/test/java/networkgame/lobby/LobbyWalkAreaTest.java)

**networkgame.protocol**

[DogWaveStateTest.java](src/test/java/networkgame/protocol/DogWaveStateTest.java), [GameMoveInputTest.java](src/test/java/networkgame/protocol/GameMoveInputTest.java), [GameMoveStateTest.java](src/test/java/networkgame/protocol/GameMoveStateTest.java), [GameResultTest.java](src/test/java/networkgame/protocol/GameResultTest.java), [MessageCodecTest.java](src/test/java/networkgame/protocol/MessageCodecTest.java), [StartMessageTest.java](src/test/java/networkgame/protocol/StartMessageTest.java), [TrainCountTest.java](src/test/java/networkgame/protocol/TrainCountTest.java), [TrainPassengersTest.java](src/test/java/networkgame/protocol/TrainPassengersTest.java)

**networkgame.server**

[DispatcherContinueTest.java](src/test/java/networkgame/server/DispatcherContinueTest.java), [DispatcherFixture.java](src/test/java/networkgame/server/DispatcherFixture.java), [DispatcherGameStartTest.java](src/test/java/networkgame/server/DispatcherGameStartTest.java), [DispatcherGameStateTest.java](src/test/java/networkgame/server/DispatcherGameStateTest.java), [DispatcherHeartbeatTest.java](src/test/java/networkgame/server/DispatcherHeartbeatTest.java), [DispatcherJoinTest.java](src/test/java/networkgame/server/DispatcherJoinTest.java), [DispatcherLoopLoggingTest.java](src/test/java/networkgame/server/DispatcherLoopLoggingTest.java), [DispatcherMovementTest.java](src/test/java/networkgame/server/DispatcherMovementTest.java), [DispatcherResultTest.java](src/test/java/networkgame/server/DispatcherResultTest.java), [LogCapture.java](src/test/java/networkgame/server/LogCapture.java), [ServerTest.java](src/test/java/networkgame/server/ServerTest.java), [StartedConnectionTest.java](src/test/java/networkgame/server/StartedConnectionTest.java), [TrainResultBroadcastTest.java](src/test/java/networkgame/server/TrainResultBroadcastTest.java)

**networkgame.server.game**

[FixedIndexRandom.java](src/test/java/networkgame/server/game/FixedIndexRandom.java), [GameManagerLoggingTest.java](src/test/java/networkgame/server/game/GameManagerLoggingTest.java), [GameManagerTest.java](src/test/java/networkgame/server/game/GameManagerTest.java), [GamePhaseTest.java](src/test/java/networkgame/server/game/GamePhaseTest.java), [GameProgressTest.java](src/test/java/networkgame/server/game/GameProgressTest.java), [LoadingRoundTest.java](src/test/java/networkgame/server/game/LoadingRoundTest.java), [MatchRunnerFixture.java](src/test/java/networkgame/server/game/MatchRunnerFixture.java), [MatchRunnerMovementTest.java](src/test/java/networkgame/server/game/MatchRunnerMovementTest.java), [MatchRunnerResultTest.java](src/test/java/networkgame/server/game/MatchRunnerResultTest.java), [MatchRunnerStateTest.java](src/test/java/networkgame/server/game/MatchRunnerStateTest.java), [MatchRunnerTest.java](src/test/java/networkgame/server/game/MatchRunnerTest.java)

**networkgame.server.lobby**

[LobbyHostAndReadyTest.java](src/test/java/networkgame/server/lobby/LobbyHostAndReadyTest.java), [LobbyLoggingTest.java](src/test/java/networkgame/server/lobby/LobbyLoggingTest.java), [LobbyTest.java](src/test/java/networkgame/server/lobby/LobbyTest.java), [PlayerManagerTest.java](src/test/java/networkgame/server/lobby/PlayerManagerTest.java)

**networkgame.server.session**

[HeartbeatTest.java](src/test/java/networkgame/server/session/HeartbeatTest.java), [RejectDeliveryTest.java](src/test/java/networkgame/server/session/RejectDeliveryTest.java), [SessionManagerTest.java](src/test/java/networkgame/server/session/SessionManagerTest.java)

**networkgame.util**

[LogTest.java](src/test/java/networkgame/util/LogTest.java), [Utf8LineReaderTest.java](src/test/java/networkgame/util/Utf8LineReaderTest.java), [Utf8LineWriterTest.java](src/test/java/networkgame/util/Utf8LineWriterTest.java)

</details>

## 배포 서버

클라우드에 띄운 서버의 공인 IP는 `129.203.160.45`입니다. 포트는 `ServerMain`의 `PORT`를 따릅니다.

클라이언트는 기본으로 `localhost`에 접속합니다. 배포 서버에 붙으려면 `ClientMain`의 `HOST`를 위 IP로 바꿔 실행하세요.

## 문서

- [설계 기준안](docs/architecture.md): 스레드 구조, 라운드 흐름, 메시지 처리 방식
- [스레드 구조도](docs/thread-diagram/): 서버·클라이언트 스레드와 큐 그림, 메시지가 지나가는 순서 (버전별)
- [미니게임 목록](docs/minigames.md): 메인/후보 게임, 형식(개인전·2:2·1:나머지), 동시성 포인트
- [라이브러리 사용법](docs/libraries.md): FlatLaf, MigLayout, Jackson 사용법
- [개발 컨벤션](CONTRIBUTING.md): Java 주석, 테스트 및 Git 규칙
