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

Gradle은 JDK 25가 없으면 첫 빌드 때 자동으로 받습니다. Eclipse에서 직접 실행하려면 먼저 [Eclipse 설정](#eclipse-설정)을 완료하세요.

기본 접속 대상은 [Oracle Cloud 배포 서버](#배포-서버)입니다. [로컬에서 테스트](#로컬에서-테스트)할 때만 서버를 직접 실행합니다.

1. IDE에서 `networkgame.client.ClientMain`을 실행하고 이름을 입력합니다.
2. 같은 로비에 두 명 이상 모이면 참가자는 준비 버튼을 누르고 방장은 게임을 시작합니다.

Gradle의 `run`은 클라이언트만 실행합니다. 여러 클라이언트를 실행하려면 각각 별도 터미널을 사용합니다.

```bash
./gradlew run           # 실행 (Windows: gradlew run)
./gradlew test          # 테스트
./gradlew build         # 빌드 (build/libs/*.jar)
```

클라이언트를 실행하면 서버에 연결하기 전에 이름 입력창이 나타납니다.
서로 다른 이름을 입력하면 같은 빌드로 여러 클라이언트를 실행할 수 있습니다.
빈 이름은 다시 입력받으며, 취소하면 서버에 연결하지 않고 종료합니다.
동일 이름으로 접속하면 서버가 입장을 거절합니다.

### Eclipse 설정

1. Java 25를 지원하는 Eclipse에서 `Window → Preferences → Java → Installed JREs`를 열고 JDK 25를 등록해 기본값으로 선택합니다.
2. `File → Import → Gradle → Existing Gradle Project`에서 저장소 루트를 선택하고 Gradle Wrapper로 가져옵니다.
3. 동기화가 끝나면 [시작하기](#시작하기) 순서대로 각 클래스에서 `Run As → Java Application`을 선택합니다. 리소스를 따로 복사할 필요는 없습니다.

이미 가져온 프로젝트는 프로젝트를 우클릭하고 `Gradle → Refresh Gradle Project`를 실행해 변경된 리소스 설정을 반영하세요.

## 배포 서버

[ClientMain](src/main/java/networkgame/client/ClientMain.java)의 `ORACLE_CLOUD_HOST`는 `129.203.160.45`입니다. 최초 접속과 재접속 모두 선택한 `HOST`와 포트 `12345`를 사용합니다.

### 로컬에서 테스트

1. `ClientMain`에서 `HOST = ORACLE_CLOUD_HOST` 선언 앞에 `//`를 붙이고 `HOST = LOCAL_HOST` 선언 앞의 `//`를 지웁니다.
2. IDE에서 `networkgame.server.ServerMain`을 먼저 실행한 뒤 클라이언트를 다시 실행하면 `localhost`에 접속합니다.
3. 배포 서버로 돌아가려면 두 줄의 주석을 원래대로 바꾸고 클라이언트를 다시 실행합니다.

## 문서

- [설계 기준안](docs/architecture.md): 스레드 구조, 라운드 흐름, 메시지 처리 방식
- [스레드 구조도](docs/thread-diagram/): 서버·클라이언트 스레드와 큐 그림, 메시지가 지나가는 순서 (버전별)
- [미니게임 목록](docs/minigames.md): 메인/후보 게임, 형식(개인전·2:2·1:나머지), 동시성 포인트
- [라이브러리 사용법](docs/libraries.md): FlatLaf, MigLayout, Jackson 사용법
- [개발 컨벤션](CONTRIBUTING.md): Java 주석, 테스트 및 Git 규칙
