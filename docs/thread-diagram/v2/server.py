"""v2 서버 배치도. python docs/thread-diagram/v2/server.py 로 server.svg를 갱신한다."""

import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
from svg import Diagram

d = Diagram(1000, 560)

d.node(40, 24, 160, 40, "title", ["Client"])
d.node(560, 24, 300, 40, "title", ["Server  :12345"])
d.rect(20, 84, 200, 450, "process", r=12)
d.text(120, 300, "Client", weight=600)
d.text(120, 322, "(클라이언트 전체도)", size=13, weight=400, color="#57606a")
d.rect(340, 84, 640, 450, "process", r=12)

# 접속을 받는 스레드
d.node(765, 104, 200, 56, "thread", ["Acceptor", "accept() · Session 등록"])

# 접속별 Session과 스레드
d.out.append('<rect x="270" y="170" width="440" height="330" rx="10" fill="#ffffff" '
             'stroke="#57606a" stroke-width="1.4" stroke-dasharray="6 4"/>')
d.text(525, 194, "Session (접속마다 하나)", weight=600)
d.text(525, 216, "close()는 CAS로 한 번만 실행", size=12, weight=400, color="#57606a")
d.line(340, 230, 340, 500)  # Session 안에서도 서버 테두리가 보이게 박스보다 먼저 긋는다
d.node(290, 250, 200, 56, "thread", ["Reader", "readLine() · decodeClient()"])
d.node(290, 400, 200, 56, "thread", ["Writer", "JSON 한 줄 전송"])
d.node(530, 400, 160, 56, "queue", ["sendQueue", "ServerMsg"])

# 서버 공용 큐와 요청 처리 루프
d.node(765, 238, 200, 80, "queue", ["receiveQueue", "Received(sessionId, msg)", "Leave(sessionId)"])
d.node(765, 387, 200, 82, "loop", ["DispatcherLoop", "33ms마다 큐 처리", "입장자·진행 단계 관리"])

d.arrow([(763, 132), (660, 132), (660, 168)], "make")
d.text(676, 150, "Session.start()", size=12, weight=400, color="#57606a", anchor="start")
d.arrow([(220, 278), (288, 278)], "tcp", "TCP", (254, 278))
d.arrow([(290, 428), (222, 428)], "tcp", "TCP", (256, 428))
d.arrow([(490, 278), (763, 278)], "recv")
d.text(623, 261, "수신 메시지 · 연결 종료", size=12, weight=400, color="#57606a")
d.arrow([(865, 318), (865, 385)], "loop")
d.text(881, 351, "poll()", size=12, weight=400, color="#57606a", anchor="start")
d.arrow([(765, 428), (692, 428)], "send")
d.text(865, 490, "SessionManager를 통해 응답 전달", size=12, weight=400, color="#57606a")
d.arrow([(530, 428), (492, 428)], "send")
d.text(510, 382, "take()", size=11, weight=400, color="#57606a")

d.save(HERE / "server.svg")
