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

기본 설정은 **Oracle Cloud**입니다. 각자 `ClientMain`만 실행하면 같은 서버에 접속합니다. 한 PC에서 두 명으로 시연하려면 클라이언트 창을 두 개 열고 서로 다른 닉네임을 입력하세요.

| 실행 환경 | 접속 주소 | 실행 순서 |
| --- | --- | --- |
| [Oracle Cloud](#클라우드에서-실행하기) (기본) | `129.203.160.45:12345` | 각 참가자가 `ClientMain` 실행 |
| [로컬 서버](#같은-pc에서-로컬-서버로-실행하기) | `localhost:12345` | `HOST` 전환 → `ServerMain` 한 번 실행 → 같은 PC에서 `ClientMain` 2~4회 실행 |

### Eclipse 설정

1. Java 25를 지원하는 Eclipse에서 **Window → Preferences → Java → Installed JREs**를 엽니다. JDK 25가 목록에 없으면 **Add → Standard VM**에서 JDK 25 설치 폴더를 선택합니다. JDK 25를 기본값으로 지정하고 **Apply and Close**를 누릅니다.
2. **File → Import → Gradle → Existing Gradle Project**에서 `gradlew`와 `build.gradle.kts`가 있는 프로젝트 루트를 선택합니다. Gradle Wrapper를 사용해 가져온 뒤 동기화가 끝날 때까지 기다립니다.
3. 이미 가져온 프로젝트라면 프로젝트를 우클릭하고 **Gradle → Refresh Gradle Project**를 선택합니다. 이미지와 음향은 Gradle이 리소스로 등록하므로 따로 복사할 필요가 없습니다.
4. **Package Explorer → src/main/java** 아래에서 실행할 클래스를 찾아 우클릭한 뒤 **Run As → Java Application**을 선택합니다.

| 실행 대상 | 패키지 | 클래스 |
| --- | --- | --- |
| 게임 클라이언트 | `networkgame.client` | [ClientMain.java](src/main/java/networkgame/client/ClientMain.java) |
| 로컬 서버 | `networkgame.server` | [ServerMain.java](src/main/java/networkgame/server/ServerMain.java) |

### 클라우드에서 실행하기

1. `ClientMain.java`에서 아래 기본 설정을 사용합니다. 로컬로 전환한 적이 없다면 그대로 실행하세요.

   ```java
   // private static final String HOST = LOCAL_HOST;
   private static final String HOST = ORACLE_CLOUD_HOST;
   ```

2. `ClientMain`을 실행하고 닉네임을 입력합니다. 클라우드에 서버가 있으므로 PC에서 `ServerMain`을 실행할 필요가 없습니다.
3. Eclipse의 **Console**에서 `서버 연결 129.203.160.45:12345`를 확인합니다. 다른 참가자도 같은 절차로 접속한 뒤 [로비에서 게임을 시작합니다](#로비에서-게임-시작하기).

### 같은 PC에서 로컬 서버로 실행하기

1. 실행 중인 클라이언트를 종료합니다. `ClientMain.java`에서 `LOCAL_HOST`를 선택한 줄의 주석을 풀고 `ORACLE_CLOUD_HOST`를 선택한 줄은 주석 처리합니다. 아래처럼 `HOST` 선언 하나만 활성화한 뒤 저장하세요.

   ```java
   private static final String HOST = LOCAL_HOST;
   // private static final String HOST = ORACLE_CLOUD_HOST;
   ```

2. `ServerMain`을 한 번 실행합니다. 서버 콘솔에 `서버 수신 시작 port=12345`가 뜨면 서버를 켜 둡니다.
3. 같은 PC에서 `ClientMain`을 실행하고 첫 번째 이름을 입력합니다. 첫 창을 열어 둔 채 `ClientMain`을 다시 실행해 두 번째 이름을 입력합니다.
4. 두 클라이언트의 콘솔에 각각 `서버 연결 localhost:12345`가 표시되고 두 창에 같은 참가자가 보이는지 확인합니다.

`localhost`는 각자 실행 중인 PC를 가리킵니다. 서로 다른 PC에서 함께 플레이하려면 위의 [클라우드 설정](#클라우드에서-실행하기)으로 되돌리고 클라이언트를 다시 실행하세요.

### 로비에서 게임 시작하기

1. 2~4명이 서로 다른 닉네임으로 입장합니다. 이름 입력을 취소하면 서버에 접속하지 않고 종료합니다.
2. 방장 화면에는 **게임 시작**, 나머지 참가자 화면에는 **준비** 버튼이 보입니다. 방장을 제외한 전원이 **준비**를 누르면 방장이 **게임 시작**을 누릅니다.
3. 각 창에 로딩 화면이 2초, 조작 안내가 5초 동안 표시됩니다. 모든 참가자가 로딩을 마치면 경기가 시작됩니다.
4. 경기 결과를 5초간 확인합니다. 남은 인원으로 진행할 종목이 있으면 다음 경기를 준비하고, 두 경기가 끝났거나 진행할 수 있는 종목이 없으면 로비로 돌아갑니다.

### 실행이 안 될 때

| 증상 | 확인할 내용 |
| --- | --- |
| 에셋 오류가 뜸 | 프로젝트 루트를 가져왔는지 확인한 뒤 **Gradle → Refresh Gradle Project**를 실행합니다. |
| 연결 실패가 뜸 | 콘솔의 `서버 연결 실패` 뒤에 나온 주소를 확인합니다. 클라우드라면 인터넷 연결과 배포 서버 상태를, 로컬이라면 서버 콘솔의 수신 시작 로그를 확인합니다. |
| 로컬 서버에서 포트 사용 중 오류가 남 | 이미 실행한 `ServerMain`이 있는지 확인합니다. 두 번째 창부터는 `ClientMain`만 실행합니다. |
| 입장이 거절됨 | 이름이 겹치면 새 이름으로 다시 접속합니다. 4명이 접속했거나 경기가 시작됐다면 빈자리가 생기고 로비로 돌아온 뒤 접속합니다. |
| 게임 시작 버튼이 비활성화됨 | 같은 로비에 두 명 이상 있는지, 방장 외 참가자가 모두 준비했는지 확인합니다. |

### 터미널에서 실행하기

프로젝트 루트에서 Gradle Wrapper를 사용합니다. JDK 25가 없으면 Gradle이 첫 빌드 때 내려받습니다. `run`은 현재 `HOST` 설정으로 클라이언트 하나를 실행합니다. 여러 창을 열 때는 터미널을 하나씩 추가하세요. 로컬 모드에서는 먼저 IDE에서 `ServerMain`을 실행합니다.

| 작업 | Windows PowerShell | macOS · Linux |
| --- | --- | --- |
| 클라이언트 실행 | `.\gradlew.bat run` | `./gradlew run` |
| 자동 테스트 | `.\gradlew.bat test` | `./gradlew test` |
| 포맷 검사 | `.\gradlew.bat spotlessCheck` | `./gradlew spotlessCheck` |
| 포맷 검사 후 빌드와 테스트 | `.\gradlew.bat build -x spotlessCheck` | `./gradlew build -x spotlessCheck` |

[GitHub Actions](.github/workflows/ci.yml)와 같은 순서로 검증하려면 포맷 검사를 먼저 실행하고 통과한 뒤 마지막 행의 명령을 실행합니다. 테스트 결과는 `build/reports/tests/test/index.html`에서 확인할 수 있습니다.

## 전체 프로토콜 문서 (Swagger 형식)

[docs/protocol.html](docs/protocol.html)을 내려받아 브라우저로 엽니다. 저장소를 이미 내려받았다면 해당 파일을 바로 열 수 있습니다. 문서 서버를 실행할 필요가 없습니다.

- **프로토콜 문서**에서 `JOIN`을 검색하고 **정상 입장**과 **정원 초과**를 차례로 선택합니다. 입장 승인 시 받는 `WELCOME`, `READY_STATE`와 정원이 찼을 때 받는 `REJECT`의 `FULL` 사유를 비교할 수 있습니다.
- **통신 흐름**에서 요청과 응답이 오가는 순서를 시퀀스 다이어그램으로 확인합니다.
- **아키텍처**에서 클라이언트와 서버의 클래스가 메시지를 처리하는 경로를 확인합니다.

기본 예제는 저장된 응답과 로그를 보여 줍니다. 입력을 바꾸면 브라우저에서 결과를 모의 실행하며, 실제 게임 서버로 메시지를 보내지 않습니다.

## Java 소스

제출 기준 소스는 [`089b5ef`](https://github.com/networkMinigame/minigame/commit/089b5ef518552fc618fc83044a6f60303d6ecfa4)입니다.

- [게임 본체 소스](src/main/java)
- [자동 테스트 소스](src/test/java)

## 문서

- [설계 기준안](docs/architecture.md): 스레드 구조, 라운드 흐름, 메시지 처리 방식
- [스레드 구조도](docs/thread-diagram/): 서버·클라이언트 스레드와 큐 그림, 메시지가 지나가는 순서 (버전별)
- [미니게임 목록](docs/minigames.md): 메인/후보 게임, 형식(개인전·2:2·1:나머지), 동시성 포인트
- [라이브러리 사용법](docs/libraries.md): FlatLaf, MigLayout, Jackson 사용법
- [개발 컨벤션](CONTRIBUTING.md): Java 주석, 테스트 및 Git 규칙
