# 개발 컨벤션

## 작업 흐름

1. 작업 내용을 이슈로 먼저 등록한다.
2. 최신 `main`에서 작업 브랜치를 만들고 해당 브랜치에서 수정·커밋한다.
3. 작업 브랜치를 푸시한 뒤 `main`을 대상으로 PR을 만든다. PR을 만들 때 Assignees에 담당자를 지정하고 Labels와 Projects를 설정한다. PR 본문에 `Closes #이슈번호`를 적어 Development에 해당 이슈를 연결한다.
4. 변경 내용을 검증하고 리뷰를 확인한 뒤 squash merge한다. 작업 브랜치의 커밋들을 하나로 합쳐 `main`에 반영한다.

## Java 주석

메서드는 호출부에서 동작이 드러나도록 이름을 짓고, 이름만으로 설명이 충분하면 Javadoc을 생략한다.

## 테스트

테스트는 **given / when / then** 방식으로 작성한다.

## 로깅

클래스마다 SLF4J 로거를 직접 선언한다. 메시지에 넣을 값은 `{}`로 표시하고, 호출 경로까지 기록할 때는 예외를 마지막 인자로 넘긴다.

```java
private static final Logger log = LoggerFactory.getLogger(Server.class);

// 서버가 연결을 받을 수 없을 때
log.error("서버 수신 실패 port={}", port, e);
```

접속·입장·종료는 `INFO`, 일반 메시지 송수신은 `DEBUG`, 반복되는 이동 좌표는 `TRACE`로 기록한다. 서버가 잘못된 메시지를 건너뛰면 `WARN` 한 줄에 세션 ID, 예외 종류, 처리 결과를 남긴다. 이때 전체 예외는 `DEBUG`에 기록한다. 서버의 요청 처리 자체가 중단되면 `ERROR`에 실패한 작업과 전체 예외를 함께 남긴다.

로컬에서는 Gradle로 서버나 클라이언트를 실행하면 게임 코드(`networkgame`)의 `TRACE`부터 콘솔에 표시된다. IntelliJ에서 Gradle을 거치지 않고 직접 실행할 때는 실행 구성의 VM 옵션에 `-Dnetworkgame.log.level=TRACE`를 지정한다.

Oracle Cloud 배포 서버는 기본 `INFO` 이상을 표준출력에 남긴다. systemd가 `networkgame.service`의 출력을 `/var/log/journal/`에 보관하며, `journalctl -u networkgame -f`로 실시간 조회한다.

## 커밋 컨벤션

- `git push --force`는 금지한다.
- `git push --force-with-lease`는 작업 브랜치에서만 허용한다. `main`·`master` 같은 기본 브랜치에서는 금지한다.
- `feat:` 기능 추가
- `fix:` 버그 수정
- `refactor:` 기능 변경 없는 코드 구조 개선
- `docs:` 문서 수정
- `chore:` 설정/빌드 관련
- `test:` 테스트 작성, 수정
