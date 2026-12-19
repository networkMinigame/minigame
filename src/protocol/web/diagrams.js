// 참가자 번호는 각 그림의 actors 순서다. C/와 S/로 시작하는 메시지는 해당 문서와 연결한다.
const sequences = [
  {
    title:'로비 입장', actors:['신규 참가자','DispatcherLoop','Lobby','기존 참가자'],
    note:'이름 중복과 정원 초과는 로비가 판정합니다. 로딩 이후 입장 시도는 DispatcherLoop가 먼저 걸러 GAME_STARTED로 거절합니다.',
    steps:[
      [0,1,'C/JOIN'], [1,2,'입장 판정'],
      ['alt','입장 승인'], [2,1,'전송 목록','return'], [1,0,'S/WELCOME'], [1,3,'S/JOINED'],
      [1,0,'S/READY_STATE'], [1,3,'S/READY_STATE'],
      ['else','이름 중복 또는 정원 초과'], [2,1,'거절 사유','return'], [1,0,'S/REJECT'], ['end']
    ]
  },
  {
    title:'이동과 준비', actors:['참가자','DispatcherLoop','Lobby','방장'],
    note:'로비 이동은 같은 틱에 승인된 마지막 상태만 다른 참가자에게 보냅니다. 준비 목록은 상태가 바뀔 때 방장을 포함한 전원에게 보냅니다.',
    steps:[
      [0,1,'C/MOVE'],[1,2,'위치와 방향 검사'],['opt','이동 범위 안에서 상태 변경'],
      [1,2,'이동 변경분 조회'],[2,1,'전송 목록','return'],[1,3,'S/MOVED'],['end'],
      [0,1,'C/READY'],[1,2,'참가자 준비 변경'],['opt','준비 상태 변경'],
      [2,1,'전송 목록','return'],[1,0,'S/READY_STATE'],[1,3,'S/READY_STATE'],['end']
    ]
  },
  {
    title:'경기 시작', actors:['방장','DispatcherLoop','MatchRunner','GameManager'],
    note:'2~4명 모두 준비해야 방장이 시작할 수 있습니다. LOAD_GAME과 START는 전원에게 전송하며 그림은 방장 연결을 기준으로 보여줍니다.',
    steps:[
      [0,1,'C/START_REQUEST'], ['alt','방장 요청 · 전원 준비'],
      [1,2,'시작 요청'], [2,3,'시작 요청'], [3,2,'로딩 정보','return'], [2,1,'전송 목록','return'], [1,0,'S/LOAD_GAME'],
      ['note','클라이언트 로딩 표시 후 튜토리얼 5초'],
      [0,1,'C/LOAD_COMPLETE'], [1,3,'로딩 완료 기록'],
      ['note','전원 완료 · 서버 기준 2초 이상 15초 미만'], [1,2,'시작 조건 확인'], [2,3,'시작 조건 확인'],
      [3,2,'시작 정보','return'], [2,1,'전송 목록','return'], [1,0,'S/START'],
      ['else','방장 권한 없음 · 인원 부족 · 준비 미완료'], ['note','요청 무시 · 로비 유지'], ['end']
    ]
  },
  {
    title:'로딩 취소', actors:['참가자','DispatcherLoop','MatchRunner','GameManager'],
    note:'로딩 중 참가자가 나가거나 튜토리얼을 포함해 15초가 되면 취소합니다. DispatcherLoop는 시간 초과를 먼저 검사하므로 같은 틱의 LOAD_COMPLETE는 무시됩니다.',
    steps:[
      [1,0,'S/LOAD_GAME'], ['alt','다른 참가자가 로딩 중 연결 종료'], [1,0,'S/LEFT'], [1,2,'참가자 퇴장'],
      [2,3,'이탈로 취소'], ['else','로딩 시작 후 15초 경과'], [1,2,'시간 초과 확인'],
      [2,3,'시간 초과 취소'], ['end'], [3,2,'취소된 회차','return'], [2,1,'전송 목록','return'],
      [1,0,'S/LOADING_CANCELLED'], [1,0,'S/READY_STATE']
    ]
  },
  {
    title:'피하기', actors:['참가자','DispatcherLoop','MatchRunner','DodgeMatch'],
    note:'서버가 입력을 반영하고 경기 상태를 주기적으로 전송합니다. 이동 입력과 상태 전송은 일대일로 대응하지 않습니다.',
    steps:[ [0,1,'C/GAME_MOVE_INPUT'],[1,2,'이동 입력 전달'],[2,3,'입력 방향 저장'],
      ['loop','경기 진행 중'], [1,2,'경기 진행'],[2,3,'직전 입력으로 갱신'],
      [1,2,'상태 전송 확인'],[2,1,'전송 목록','return'],
      [1,0,'S/GAME_MOVE_STATE'],[1,0,'S/DOG_WAVE_STATE'],['end'],['note','경기 종료'],[1,0,'S/GAME_MOVE_STATE'],[1,0,'S/GAME_RESULT']]
  },
  {
    title:'열차', actors:['참가자','DispatcherLoop','MatchRunner','GameManager'],
    note:'START 이후 승객 목록을 받습니다. GameManager가 TrainMatch에 답안을 전달합니다. 각자 제출한 수는 공개하지 않습니다. 경기 종료 시 마지막 위치와 순위를 차례로 받습니다.',
    steps:[[1,0,'S/START'],[1,0,'S/TRAIN_PASSENGERS'],['loop','시간 안에 답안 변경 가능'],[0,1,'C/TRAIN_COUNT'],
      [1,2,'답안 전달'],[2,3,'답안 제출'],['end'],['note','경기 시작 후 10초 경과'],[1,2,'종료 판정'],[2,3,'열차 순위 요청'],[3,2,'경기 결과','return'],
      [2,1,'전송 목록','return'],[1,0,'S/GAME_MOVE_STATE'],[1,0,'S/GAME_RESULT']]
  },
  {
    title:'결과와 복귀', actors:['참가자','DispatcherLoop','MatchRunner','GameManager'],
    note:'경기 결과를 5초간 표시한 뒤 현재 인원으로 가능한 미진행 게임을 고릅니다. 전원이 퇴장하면 대기 없이 경기 상태를 비웁니다.',
    steps:[[1,0,'S/GAME_RESULT'],['note','결과 표시 5초 경과'],[1,2,'결과 표시 종료 확인'],[2,3,'다음 경기 결정'],
      ['alt','시작할 수 있는 미진행 게임이 있음'],[3,2,'새 로딩 회차','return'],[2,1,'전송 목록','return'],[1,0,'S/LOAD_GAME'],
      ['else','모든 경기 완료 또는 인원 부족'],[3,2,'로비 복귀','return'],[2,1,'전송 목록','return'],
      [1,0,'S/LOBBY_RETURNED'],[1,0,'S/READY_STATE'],['end']]
  },
  {
    title:'연결 유지', actors:['클라이언트','DispatcherLoop','Heartbeat','SessionManager'],
    note:'클라이언트 Reader가 PING의 값을 PONG으로 돌려보냅니다. 서버는 마지막 응답을 처리한 시각으로 연결을 관리합니다.',
    steps:[['loop','입장한 세션 · 3초 주기'],[1,2,'연결 확인'],[2,1,'전송 목록','return'],[1,0,'S/PING'],
      [0,1,'C/PONG'],[1,2,'응답 시각 기록'],['end'],['opt','10초 이상 응답 없음'],[1,2,'시간 초과 확인'],
      [2,1,'종료 대상','return'],[1,3,'연결 종료'],['end']]
  }
]

const ink = 'var(--edge)', green = 'var(--teal)', blue = 'var(--blue)'
const amber = 'var(--gold)'
const escape = s => s.replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;')
const label = (x,y,text,style='') => `<text x="${x}" y="${y}" class="${style}">${escape(text)}</text>`
const box = (x,y,w,h,fill,stroke='none',r=5) =>
  `<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="${r}" fill="${fill}" stroke="${stroke}"/>`
const path = (d,color=ink,extra='') => `<path d="${d}" fill="none" stroke="${color}" stroke-width="1.5" ${extra}/>`

function canvas(title,height,content) {
  const prefix = 'svg-' + title.replaceAll(' ','-') + '-'
  const markers = [ink,green,blue,amber].map((color,i) =>
    `<marker id="${prefix}arrow${i}" markerWidth="8" markerHeight="8" refX="7" refY="4" orient="auto">
       <path d="M0 0L8 4L0 8Z" fill="${color}"/></marker>`).join('')
  return `<svg class="drawing" viewBox="0 0 1000 ${height}" aria-label="${title}">
    <defs>${markers}
      <marker id="${prefix}diamond" markerWidth="14" markerHeight="10" refX="0" refY="5" orient="auto">
        <path d="M0 5L7 1L14 5L7 9Z" fill="${ink}"/></marker>
      <marker id="${prefix}implements" markerWidth="12" markerHeight="12" refX="11" refY="6" orient="auto">
        <path d="M0 1L11 6L0 11Z" fill="var(--paper)" stroke="${ink}"/></marker>
    </defs>${content.replaceAll('url(#','url(#'+prefix)}</svg>`
}

const at = i => 110 + i*260

// 좁은 화면에서도 같은 순서와 분기, 메시지 링크를 유지한다.
function compactSequence({actors, steps}) {
  const rows = steps.map(([from,to,name,kind]) => {
    if (from === 'end') return '<li class="branchEnd" aria-hidden="true"></li>'
    if (from === 'note') return `<li class="stepNote">${escape(to)}</li>`
    if (typeof from === 'string') return `<li class="branch"><b>${from}</b> ${escape(to)}</li>`
    const route = `<small>${actors[from]} → ${actors[to]}</small>`
    if (name.startsWith('C/') || name.startsWith('S/')) {
      return `<li><a href="#${name}" class="${name[0]}">${route}<strong>${name.slice(2)} ↗</strong></a></li>`
    }
    return `<li>${route}${kind === 'return' ? '반환 · ' : ''}${escape(name)}</li>`
  })
  return '<ol class="steps">' + rows.join('') + '</ol>'
}

function participant(name,i,end) {
  const x = at(i)
  return path(`M${x} 59V${end}`,'var(--guide)','stroke-dasharray="5 5"') +
    box(x-103,15,206,44,i===1 ? 'var(--mint)' : 'var(--surface)', i===1 ? 'var(--state-edge)' : 'var(--guide)') +
    label(x,42,name,'actor') + box(x-5,end-5,10,10,'var(--guide)')
}

function signal(step,y) {
  const [from,to,name,kind] = step
  const side = name.startsWith('C/') ? 1 : name.startsWith('S/') ? 2 : 0
  const color = [ink,green,blue][side]
  const text = side ? name.slice(2) : name
  const x = (at(from)+at(to))/2
  const dashed = kind === 'return' ? 'stroke-dasharray="6 4"' : ''
  const end = at(to) + Math.sign(from-to)*7
  const arrow = path(`M${at(from)} ${y}H${end}`,color,`marker-end="url(#arrow${side})" ${dashed}`)
  const msg = label(x,y-9,text,`signal s${side}`)
  const content = side ? `<a href="#${name}">${msg}</a>` : msg
  return arrow + content
}

function sequence(scene) {
  let y=72, start=0, frames='', body='', active=[]
  for (const step of scene.steps) {
    const [kind,text] = step
    if (typeof kind === 'number') {
      body += signal(step,y+31)
      if (kind === 1 || text === 1) active.push(y+31)
      y += 48
    } else if (kind === 'end') {
      frames += box(22,start,956,y-start+4,'none','var(--guide)',3)
      y+=15
    } else if (kind === 'note') {
      body += box(270,y+2,460,29,'var(--queue)') + label(500,y+22,text,'annotation')
      y+=39
    } else {
      if (kind === 'else') body+=path(`M22 ${y}H978`,'var(--guide)','stroke-dasharray="6 4"')
      else start=y
      body += box(22,y,63,28,'var(--hover)','none',2)+label(53,y+19,kind,'actor')+
        label(99,y+20,'[ '+text+' ]','condition')
      y+=34
    }
  }
  const lanes = scene.actors.map((name,i) => participant(name,i,y+10)).join('')
  const activation = box(at(1)-5,active[0]-5,10,active.at(-1)-active[0]+10,'var(--mint)','var(--state-edge)',1)
  return canvas(scene.title,y+30,lanes+activation+frames+body) + compactSequence(scene)
}

// 큰 구조도는 docs/client-structure.md와 docs/thread-diagram/v2/server.svg의 책임 경계를 따른다.
const colors = {
  neutral:['var(--surface)','var(--guide)'], thread:['var(--node)','var(--blue)'], queue:['var(--queue)','var(--gold)'],
  state:['var(--mint)','var(--state-edge)'], screen:['var(--sky)','var(--blue)'], plain:['var(--node)','var(--guide)']
}

function group(x,y,w,h,name,tone='neutral',dashed=false) {
  const [fill,stroke] = colors[tone]
  const rect = box(x,y,w,h,fill,stroke,12)
  return `<g class="boundary" stroke-dasharray="${dashed ? '8 6' : 'none'}">${rect}</g>` +
    label(x+w/2,y+35,name,'areaTitle')
}

function node(x,y,name,role,tone='plain',width=260) {
  const [fill,stroke] = colors[tone]
  return `<g class="classBox">${box(x-width/2,y-42,width,84,fill,stroke,6)}
      ${label(x,y-8,'«'+role+'»','role') + label(x,y+21,name,'className')}</g>`
}

function line(d,color=0) {
  return path(d,[ink,green,blue,amber][color],`marker-end="url(#arrow${color})"`)
}

function serverOverview() {
  const groups = group(10,10,155,498,'클라이언트') + group(213,10,777,498,'서버') +
    group(238,121,447,359,'Session · 연결마다 하나','plain',true)
  const nodes = node(843,80,'Acceptor','Thread','thread',244) +
    node(353,230,'Reader','Thread','thread',174) +
    node(353,410,'Writer','Thread','thread',174) +
    node(572,410,'sendQueue','Queue','queue',180) +
    node(843,230,'receiveQueue','Queue','queue',244) +
    node(843,410,'DispatcherLoop','Thread','state',244)
  const links = line('M721 80H554V119') + label(634,69,'세션 생성','edgeLabel') +
    line('M88 230H263') + label(198,213,'TCP','edgeLabel') +
    line('M440 230H718',2) + label(580,213,'수신 · 연결 종료','edgeLabel') +
    line('M843 272V365',1) + label(899,324,'처리','edgeLabel') +
    line('M721 410H665',3) + label(692,392,'응답','edgeLabel') +
    line('M482 410H443',3) + line('M266 410H88') + label(198,393,'TCP','edgeLabel')
  return canvas('서버 연결과 메시지 처리',520,groups+links+nodes)
}

const screens = {Lobby:'로비', Dodge:'피하기', Train:'열차'}
function clientOverview(screen='Lobby') {
  const groups = group(10,10,642,530,'화면 · Swing EDT','screen') +
    group(690,10,300,530,'네트워크 · Client')
  const nodes = node(164,122,'ScreenRouter','Router') +
    node(486,122,'ClientFrontController','Front Controller','thread',292) +
    node(164,289,screen+'Controller','Controller','thread') +
    node(486,289,screen+'State','Model','state') +
    node(164,455,screen+'View','View') +
    node(840,122,'ReadHandler','Thread','thread') +
    node(840,289,'sendQueue','Queue','queue') +
    node(840,455,'WriteHandler','Thread','thread')
  const links = line('M710 122H635',2) + label(670,105,'수신','edgeLabel') +
    line('M340 122H297') + line('M164 164V244') +
    label(221,205,'입력 전달','edgeLabel') +
    line('M294 289H353',1) + label(325,230,'상태 갱신','edgeLabel') +
    line('M164 331V410') + label(222,378,'표시','edgeLabel') +
    line('M277 331V377H668V289H707',3) + label(480,362,'요청 전송','edgeLabel') +
    line('M840 331V410',3) + label(906,378,'송신','edgeLabel')
  return canvas('클라이언트 MVC',550,groups+links+nodes)
}

const overviews = [
  {
    title:'클라이언트 MVC', id:'client',
    note:'클라이언트는 화면마다 MVC로 나뉩니다. Controller가 입력과 서버 메시지를 처리해 Model을 바꾸고, View는 상태를 읽어 화면을 그립니다.',
    draw:clientOverview
  },
  {
    title:'서버 구조', id:'server',
    note:'접속마다 Reader와 Writer가 하나씩 생깁니다. DispatcherLoop가 공용 큐에서 요청을 순서대로 처리하고 SessionManager를 통해 각 연결의 송신 큐로 응답을 보냅니다.',
    draw:serverOverview
  }
]

const classSections = [
  {
    title:'로비와 경기', id:'lobby',
    note:'DispatcherLoop 한 스레드에서 Lobby가 입장과 준비를 판정합니다. MatchRunner는 경기를 갱신하고 전송 대상을 정합니다. GameManager는 게임 선택과 단계 전환을 맡아 전송 시점과 경기 규칙을 분리합니다.',
    nodes:[
      [1,'DispatcherLoop','Thread','state'],
      [3,'Lobby','Service'], [5,'MatchRunner','Runner'],
      [6,'PlayerManager','Manager'], [7,'GameManager','Manager'],
      [9,'LobbyHostAndReady','State','state'], [10,'GameProgress','State','state'], [11,'LoadingRound','State','state']
    ],
    edges:[
      ['owns','M430 108V156H156V204'], ['owns','M570 108V156H844V204'],
      ['owns','M500 108V384'], ['ref','M844 288V426H630'],
      ['owns','M156 288V384'], ['owns','M286 246H328V606H286'],
      ['owns','M500 468V564'], ['owns','M630 606H714']
    ]
  },
  {
    title:'TCP 세션', id:'tcp',
    note:'Server가 연결마다 Session을 만들고 SessionManager가 전체 연결을 관리합니다. Session은 자기 연결의 읽기와 쓰기를 두 스레드에 맡깁니다.',
    nodes:[
      [1,'Server','Acceptor'],
      [4,'SessionManager','Manager'],[5,'DispatcherLoop','Thread','state'],
      [6,'Session','Connection'],[8,'Heartbeat','Monitor'],
      [9,'ReadHandler','Reader','thread'],[10,'WriteHandler','Writer','thread']
    ],
    edges:[
      ['owns','M500 108V204'], ['uses','M370 66H156V384'], ['uses','M630 66H844V204'],
      ['ref','M714 246H630'], ['owns','M844 288V384'], ['ref','M500 288V426H286'],
      ['uses','M156 468V564'], ['uses','M238 468V516H500V564']
    ]
  },
  {
    title:'미니게임', id:'games',
    note:'MatchRunner는 MiniGame을 통해 공통 입력과 시간 갱신을 처리합니다. 각 게임은 같은 인터페이스를 구현하고 자기 규칙에 따라 진행합니다.',
    nodes:[
      [0,'MatchRunner','Runner'],[1,'GameManager','Manager'],[2,'GameManager.Round','record'],
      [4,'MiniGame','interface','state'],[6,'DodgeMatch','Game'],[8,'TrainMatch','Game']
    ],
    edges:[
      ['ref','M286 66H370'], ['owns','M630 66H714'], ['ref','M844 108V246H630'],
      ['uses','M156 108V246H370'], ['impl','M156 384V336H455V288'], ['impl','M844 384V336H545V288']
    ]
  },
  {
    title:'화면 전환', id:'screens',
    note:'ClientFrontController는 서버 메시지를 Swing EDT에 넘깁니다. ScreenRouter는 현재 화면을 선택하고 화면에 맞는 Controller로 메시지를 전달합니다.',
    nodes:[
      [1,'ClientFrontController','Front Controller','thread'],
      [3,'Client','Network'],[5,'ScreenRouter','Router'],
      [6,'ReadHandler','Reader','thread'],[7,'WriteHandler','Writer','thread'],[8,'ScreenController','interface','state'],
      [9,'LobbyController','Controller'],[10,'TrainController','Controller'],[11,'DodgeController','Controller']
    ],
    edges:[
      ['ref','M430 108V156H156V204'], ['ref','M570 108V156H844V204'],
      ['uses','M156 288V384'], ['uses','M238 288V336H500V384'], ['ref','M844 288V384'],
      ['impl','M156 564V496H768V468'], ['impl','M500 564V532H810V468'], ['impl','M896 564V468']
    ]
  },
  {
    title:'로딩과 결과', id:'loading',
    note:'ScreenRouter는 PendingLoad에 준비한 화면과 이탈 기록을 보관합니다. LoadingController가 튜토리얼을 마치면 Router가 현재 회차에 한 번만 LOAD_COMPLETE를 보냅니다. 결과 화면은 GAME_RESULT를 받아 생성합니다.',
    nodes:[
      [0,'PendingLoad','State','state'],[1,'ScreenRouter','Router'],[2,'ScreenController','interface','state'],
      [3,'LoadingProgress','Model','state'],[4,'LoadingController','Controller'],[5,'LoadingScreen','interface'],
      [7,'LoadingStageView','View'],[8,'ResultController','Controller'],
      [9,'LoadingView','View'],[10,'TutorialView','View'],[11,'ResultView','View']
    ],
    edges:[
      ['owns','M370 66H286'],['ref','M630 66H714'],['uses','M560 108V150H760V204'],
      ['extends','M844 204V108'],['impl','M630 246H714'],['owns','M370 246H286'],
      ['owns','M500 288V384'],['owns','M450 468V516H156V564'],['owns','M500 468V564'],
      ['impl','M944 384H986V66H974'],['ref','M844 468V564']
    ]
  },
  {
    title:'열차 화면', id:'train',
    note:'TrainController가 TrainState를 갱신하고 TrainView에 상태 조회 함수를 전달합니다. TrainView는 참가자와 카운터 렌더러를 보관하고 남은 시간은 TrainTimerRenderer.draw로 그립니다.',
    nodes:[
      [0,'TrainState','Model','state'],[1,'TrainController','Controller'],[2,'GameMoveSender','Sender'],
      [4,'TrainView','View'],
      [6,'TrainPlayerRenderer','Renderer'],[7,'TrainCounterRenderer','Renderer'],[8,'TrainTimerRenderer','Renderer']
    ],
    edges:[
      ['owns','M370 66H286'],['owns','M630 66H714'],['owns','M500 108V204'],
      ['owns','M420 288V330H156V384'],['owns','M500 288V384'],['uses','M580 288V330H844V384']
    ]
  }
]

function classDiagram(scene) {
  const styles = {
    owns:'marker-start="url(#diamond)"', ref:'marker-end="url(#arrow0)"',
    uses:'stroke-dasharray="6 4" marker-end="url(#arrow0)"',
    extends:'marker-end="url(#implements)"',
    impl:'stroke-dasharray="6 4" marker-end="url(#implements)"'
  }
  const edges = scene.edges.map(([kind,d]) => path(d,ink,styles[kind])).join('')
  const nodes = scene.nodes.map(([i,name,role,tone]) =>
    node(156+(i%3)*344,66+Math.floor(i/3)*180,name,role,tone)).join('')
  const lastRow = Math.max(...scene.nodes.map(([i]) => Math.floor(i/3)))
  return canvas(scene.title,132 + lastRow*180,edges+nodes)
}

function screenSelector(container, drawing) {
  const pick = (key) => {
    for (const tab of container.children) tab.setAttribute('aria-pressed', tab.value === key)
    drawing.innerHTML = clientOverview(key)
  }
  for (const [key,name] of Object.entries(screens)) {
    const button = document.createElement('button')
    button.value = key
    button.textContent = name
    button.onclick = () => pick(key)
    container.append(button)
  }
  pick('Lobby')
}

function diagramPanel(item, title, enlarge) {
  const panel = document.createElement('div')
  panel.className = 'scene'
  panel.setAttribute('role','region')
  panel.setAttribute('aria-label',item.title)
  panel.innerHTML = `<div class="sceneTop"><h2>${item.title}</h2><div class="screenTabs"></div><button>크게 보기 ↗</button></div>
    <p>${item.note}</p><div class="canvas" tabindex="0"></div>`
  const drawing = panel.querySelector('.canvas')
  const picker = panel.querySelector('.screenTabs')
  picker.hidden = item.draw !== clientOverview
  if (item.draw === clientOverview) screenSelector(picker,drawing)
  else drawing.innerHTML = item.draw ? item.draw() : item.nodes ? classDiagram(item) : sequence(item)
  panel.querySelector('.sceneTop > button').onclick = () => {
    enlarge(panel,title+' · '+item.title)
    drawing.scrollTo(0,0)
  }
  return panel
}

function renderTabs(root,items,selected,title,enlarge,onChange) {
  const tabs = root.querySelector('.sceneTabs')
  const stage = root.querySelector('.stage')
  function display(item) {
    for (const button of tabs.querySelectorAll('button')) {
      button.setAttribute('aria-pressed',button.textContent === item.title)
    }
    stage.replaceChildren(diagramPanel(item,title,enlarge))
    onChange?.(item)
  }
  for (const item of items) {
    const button = document.createElement('button')
    button.textContent = item.title
    button.onclick = () => {
      if (item.id) history.replaceState(null,'','#architecture?view='+item.id)
      display(item)
      if (item.id) window.scrollTo(0,0)
    }
    tabs.append(button)
  }
  display(selected)
}

function renderArchitecture(root,title,enlarge,params) {
  const view = params.get('view')
  const selected = overviews.find(item => item.id === view) ??
    overviews.find(item => item.id === params.get('overview')) ?? overviews[0]
  const links = document.createElement('div')
  links.className = 'sectionLinks'
  const tabs = root.querySelector('.sceneTabs')
  tabs.classList.add('architectureNav')
  renderTabs(root,overviews,selected,title,enlarge,overview => {
    for (const link of links.children) link.href = sectionHref(link.dataset.section,overview.id)
  })
  tabs.append(links)
  root.insertAdjacentHTML('beforeend','<div class="legend">◆ 소유　 → 참조　 ⇢ 사용·생성　 ╌▷ 구현　 ─▷ 상속</div>')

  let destination
  for (const item of classSections) {
    const panel = diagramPanel(item,title,enlarge)
    panel.id = 'diagram-'+item.id
    panel.classList.add('classSection')
    panel.tabIndex = -1
    root.append(panel)
    if (item.id === view) destination = panel

    const link = document.createElement('a')
    link.href = sectionHref(item.id,selected.id)
    link.dataset.section = item.id
    link.textContent = item.title
    link.onclick = event => {
      if (event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return
      event.preventDefault()
      history.replaceState(null,'',link.hash)
      jumpToSection(panel)
    }
    links.append(link)
  }
  if (destination) jumpToSection(destination)
}

function sectionHref(section,overview) {
  return '#architecture?view='+section+'&overview='+overview
}

function jumpToSection(panel) {
  const tabs = document.querySelector('.architectureNav')
  const header = document.querySelector('header')
  const offset = header.offsetHeight + (getComputedStyle(tabs).position === 'sticky' ? tabs.offsetHeight : 0) + 12
  panel.focus({preventScroll:true})
  window.scrollBy(0,panel.getBoundingClientRect().top - offset)
}

export function renderDiagram(root,key,title,enlarge,query) {
  root.innerHTML = `<h1>${title}</h1><div class="sceneTabs"></div><div class="stage"></div>`
  if (key === 'architecture') {
    renderArchitecture(root,title,enlarge,new URLSearchParams(query))
    return
  }
  const index = Number(new URLSearchParams(query).get('step'))
  renderTabs(root,sequences,sequences[index] ?? sequences[0],title,enlarge,item => {
    history.replaceState(null,'','#flows?step='+sequences.indexOf(item))
  })
  root.insertAdjacentHTML('beforeend','<div class="legend"><span>실선은 메시지와 호출, 점선은 반환입니다. </span>메시지 이름을 누르면 문서로 이동합니다.</div>')
}
