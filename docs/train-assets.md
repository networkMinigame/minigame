# 열차 승객 세기 에셋 사용

[피그마 제작 보드](https://www.figma.com/design/LAU5Tj6zViumSCpRjGhBik/?node-id=200-1767)에서 입장부터 판정까지의 배치를 볼 수 있다. Swing에서 사용할 크기와 좌표는 [layout.json](../resources/train/layout.json)을 기준으로 한다. 이 파일의 승객 목록은 시안에 등장하는 승객 중 잘라 낸 객차 안에 남은 9마리의 예시 배치다.

- 이미지 경로는 클래스패스 루트를 기준으로 한다. 예를 들어 `ImageIO.read(MyPanel.class.getResource("/train/carriage.png"))`로 객차를 읽는다. 같은 이미지는 로딩할 때 한 번 읽어 여러 플레이어의 시점에서 재사용한다.
- 승객의 위치는 **양발 사이의 바닥점**이다. 스프라이트를 그릴 왼쪽 위 좌표는 `(footX - size / 2, footY - size)`다. 카메라 좌표를 뺀 다음 각 분할 칸 안에서만 그린다. 깊이 순서는 발의 Y 좌표가 작은 캐릭터부터다.
- 문을 열 때는 객차 위에 `door.backdrop`을 얹고, 같은 사각형 안에서만 `door.panel`을 왼쪽으로 민다. 문 앞을 걷는 고양이는 그 위에 그린다.
- 내 플레이어는 발밑에 `player.footCircle` 원을 그려 구분한다. 원 중심은 `footX`에서 보는 방향 쪽으로 `centerOffsetXFacing`, `footY`에서 위로 `centerRiseY`만큼 옮긴 점이다. 서 있는 그림의 발이 스프라이트 가운데보다 앞쪽에, 그림 바닥보다 위에 있기 때문이다. 원은 고양이보다 먼저 그리고, 걷는 그림에서 발이 뛰어올라도 바닥에 둔다.
- 종료 버튼·취소 버튼(`quit-wood-*`, `cancel-wood-*`, 172×68)과 종료 확인 대화상자 배경(`quit-dialog-panel.png`, 452×276)은 [피그마 UI 컴포넌트 보드](https://www.figma.com/design/LAU5Tj6zViumSCpRjGhBik/?node-id=215-2)에서 1배로 내보냈다. 버튼 그림은 둘레에 그림자 여백이 들어 있어 실제 판자는 160×52다.
- 카운터 숫자와 타이머는 분할 화면을 그린 뒤 Swing 텍스트로 표시한다. 판정용 번호는 마감 순간 승객 위치를 고정한 뒤 그린다. 플레이어는 승객 목록에서 제외한다.
