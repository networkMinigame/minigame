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

## Java 소스

제출 소스 기준 커밋은 `232f18a`입니다.

- [게임 본체 소스](src/main/java)
- [자동 테스트 소스](src/test/java)

## 배포 서버

클라우드에 띄운 서버의 공인 IP는 `129.203.160.45`입니다. 포트는 `ServerMain`의 `PORT`를 따릅니다.

클라이언트는 기본으로 `localhost`에 접속합니다. 배포 서버에 붙으려면 `ClientMain`의 `HOST`를 위 IP로 바꿔 실행하세요.

## 문서

- [설계 기준안](docs/architecture.md): 스레드 구조, 라운드 흐름, 메시지 처리 방식
- [스레드 구조도](docs/thread-diagram/): 서버·클라이언트 스레드와 큐 그림, 메시지가 지나가는 순서 (버전별)
- [미니게임 목록](docs/minigames.md): 메인/후보 게임, 형식(개인전·2:2·1:나머지), 동시성 포인트
- [라이브러리 사용법](docs/libraries.md): FlatLaf, MigLayout, Jackson 사용법
- [개발 컨벤션](CONTRIBUTING.md): Java 주석, 테스트 및 Git 규칙
