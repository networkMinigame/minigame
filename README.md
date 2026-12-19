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

### 배포 파일로 실행

[릴리스](https://github.com/networkMinigame/minigame/releases)에서 운영체제에 맞는 ZIP을 받고 압축을 모두 풉니다. Java 런타임이 포함되어 있습니다. 접속할 서버와 실행 조건은 해당 버전의 릴리스 설명을 확인하세요.

| 환경 | ZIP 파일 끝부분 | 실행 파일 |
|---|---|---|
| Windows | `windows.zip` | `networkGame.exe` |
| Mac · Apple Silicon(M 시리즈) | `macos-arm64.zip` | `networkGame.app` |
| Mac · Intel | `macos-x86_64.zip` | `networkGame.app` |

Mac 기종은 Apple 메뉴의 **이 Mac에 관하여**에서 확인합니다. Mac 앱은 Apple Developer ID 서명과 공증을 받지 않아 macOS에서 실행이 차단될 수 있습니다. 이 경우 아래 방법으로 소스에서 실행할 수 있습니다.

### 소스에서 실행

JDK를 따로 맞출 필요는 없습니다. JDK 25가 없으면 첫 빌드 때 Gradle이 자동으로 받습니다.

1. IDE에서 `networkgame.server.ServerMain`을 한 번 실행합니다.
2. 서버를 켜 둔 채 `networkgame.client.ClientMain`을 두 번 이상 실행하고 서로 다른 이름으로 입장합니다.
3. 같은 로비에 두 명이 보이면 참가자는 준비 버튼을 누르고 방장은 게임을 시작합니다.

Gradle의 `run`도 클라이언트만 실행합니다. 서버를 먼저 실행하고 클라이언트마다 별도 터미널을 사용합니다.

```bash
./gradlew run           # 실행 (Windows: gradlew run)
./gradlew test          # 테스트
./gradlew build         # 빌드 (build/libs/*.jar)
```

클라이언트를 실행하면 서버에 연결하기 전에 이름 입력창이 나타납니다.
서로 다른 이름을 입력하면 같은 빌드로 여러 클라이언트를 실행할 수 있습니다.
빈 이름은 다시 입력받으며, 취소하면 서버에 연결하지 않고 종료합니다.
동일 이름으로 접속하면 서버가 입장을 거절합니다.

## 배포 서버

클라우드에 띄운 서버의 공인 IP는 `129.203.160.45`입니다. 포트는 `ServerMain`의 `PORT`를 따릅니다.

클라이언트는 기본으로 `localhost`에 접속합니다. 배포 서버에 붙으려면 `ClientMain`의 `HOST`를 위 IP로 바꿔 실행하세요.

## 문서

- [설계 기준안](docs/architecture.md): 스레드 구조, 라운드 흐름, 메시지 처리 방식
- [스레드 구조도](docs/thread-diagram/): 서버·클라이언트 스레드와 큐 그림, 메시지가 지나가는 순서 (버전별)
- [미니게임 목록](docs/minigames.md): 메인/후보 게임, 형식(개인전·2:2·1:나머지), 동시성 포인트
- [라이브러리 사용법](docs/libraries.md): FlatLaf, MigLayout, Jackson 사용법
- [개발 컨벤션](CONTRIBUTING.md): Java 주석, 테스트 및 Git 규칙
