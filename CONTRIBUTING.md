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

## 커밋 컨벤션

- `git push --force`는 금지한다.
- `git push --force-with-lease`는 작업 브랜치에서만 허용한다. `main`·`master` 같은 기본 브랜치에서는 금지한다.
- `feat:` 기능 추가
- `fix:` 버그 수정
- `refactor:` 기능 변경 없는 코드 구조 개선
- `docs:` 문서 수정
- `chore:` 설정/빌드 관련
- `test:` 테스트 작성, 수정
