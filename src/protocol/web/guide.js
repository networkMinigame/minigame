// 설명은 서버의 처리 조건을 다룬다. 자료형과 본문 예제는 Java 선언에서 가져온다.
export const guide = {
  'C/JOIN': ['로비 입장', 'LOBBY', '서버에 닉네임을 보내 로비에 입장합니다. 서버가 플레이어 ID와 캐릭터를 배정합니다.'],
  'C/MOVE': ['로비 이동', 'LOBBY', '로비에서 이동한 위치와 바라보는 방향을 전송합니다. 이동 가능 영역 안에서 좌표나 방향이 바뀌면 같은 틱의 마지막 승인 값만 다른 참가자에게 보냅니다.'],
  'C/READY': ['준비 상태 변경', 'LOBBY', '참가자가 게임 준비를 켜거나 해제합니다. 방장은 항상 준비된 상태입니다.'],
  'C/START_REQUEST': ['경기 시작 요청', 'LOBBY', '방장이 게임 시작을 요청합니다. 참가 인원과 준비 여부를 확인한 뒤 서버가 게임을 고릅니다.'],
  'C/LOAD_COMPLETE': ['로딩 완료', 'LOADING', '클라이언트는 로딩 표시(최소 2초)와 튜토리얼(5초)을 마치면 같은 loadingId를 한 번 보냅니다. 서버는 최소 2초 경과와 전원 완료를 확인합니다. 튜토리얼을 포함해 15초가 되면 완료 처리보다 취소가 먼저입니다.'],
  'C/GAME_MOVE_INPUT': ['경기 이동 입력', 'PLAYING', '누르는 방향키 집합이 바뀌면 새 집합을 보냅니다. 모든 키를 놓으면 빈 배열을 보냅니다.'],
  'C/TRAIN_COUNT': ['열차 승객 수 제출', 'PLAYING', '열차 게임에서 센 승객 수를 보냅니다. 10초 제한 안에 제출한 마지막 유효 값으로 순위를 계산합니다.'],
  'C/PONG': ['연결 확인 응답', 'ALL', 'PING에서 받은 시각을 돌려보냅니다. 서버는 PONG을 처리한 시각을 마지막 응답 시각으로 기록합니다.'],
  'C/CHAT': ['채팅 전송', '미사용', '메시지 형식은 정의되어 있지만 현재 서버는 모든 단계에서 채팅을 무시합니다.'],
  'S/WELCOME': ['입장 승인', 'LOBBY', '입장한 본인의 ID와 본인을 포함한 전체 로비 목록을 받습니다.', 'C/JOIN'],
  'S/REJECT': ['입장 거절', '입장', '서버가 거절 사유를 보낸 뒤 연결을 닫습니다. NAME_TAKEN은 이름 중복, FULL은 정원 초과, GAME_STARTED는 로비 밖에서의 입장입니다.', 'C/JOIN'],
  'S/JOINED': ['새 참가자', 'LOBBY', '기존 참가자가 새로 입장한 플레이어 한 명의 정보를 받습니다.', 'C/JOIN'],
  'S/LEFT': ['참가자 퇴장', 'ALL', '연결이 끝난 플레이어의 ID를 남은 참가자에게 알립니다.', 'S/READY_STATE'],
  'S/MOVED': ['로비 위치 갱신', 'LOBBY', '다른 플레이어의 마지막 위치와 바라보는 방향을 받습니다.', 'C/MOVE'],
  'S/READY_STATE': ['준비 현황', 'LOBBY', '방장 ID와 방장을 포함한 준비 완료 목록을 받습니다.', 'C/READY'],
  'S/LOAD_GAME': ['게임 로딩', 'LOADING', '클라이언트는 새 회차의 경기 화면을 준비하고 튜토리얼을 5초간 표시합니다. 이전 또는 중복 회차는 무시합니다. 서버의 15초 제한은 LOAD_GAME 전송 시점부터입니다.', 'C/LOAD_COMPLETE'],
  'S/LOADING_CANCELLED': ['로딩 취소', 'LOADING', '참가자 이탈이나 15초 시간 초과로 취소된 회차를 알립니다. 현재 회차와 일치할 때 로비로 돌아갑니다.', 'S/LOAD_GAME'],
  'S/START': ['경기 시작', 'PLAYING', '서버가 정한 참가자별 시작 위치에서 경기를 시작합니다.', 'C/LOAD_COMPLETE'],
  'S/GAME_MOVE_STATE': ['경기 위치 갱신', 'PLAYING', '서버가 계산한 참가자별 좌표, 방향, 남은 생명과 무적 상태를 받습니다.', 'C/GAME_MOVE_INPUT'],
  'S/DOG_WAVE_STATE': ['돌진 상태', 'PLAYING', '피하기 경기에서 경고 중이거나 돌진 중인 개의 위치와 진행 방향을 받습니다.', 'S/GAME_MOVE_STATE'],
  'S/TRAIN_PASSENGERS': ['열차 승객 배치', 'PLAYING', '열차 경기의 참가자별 승객 배치입니다. 형식 예제는 한 명으로 줄였습니다. 전체 배치는 LOAD_COMPLETE의 열차 로딩 완료에서 확인하세요.', 'C/LOAD_COMPLETE'],
  'S/GAME_RESULT': ['경기 순위', 'RESULT', '마지막 GAME_MOVE_STATE에 이어 순위를 받습니다. 결과 표시 5초 후 현재 인원으로 가능한 미진행 경기를 로딩하거나 로비로 돌아갑니다.', 'S/LOBBY_RETURNED'],
  'S/LOBBY_RETURNED': ['로비 복귀', 'LOBBY', '경기가 끝난 뒤 현재 플레이어 목록으로 로비를 다시 구성합니다.', 'S/READY_STATE'],
  'S/PING': ['연결 확인', 'ALL', '입장한 연결에 3초마다 보냅니다. 10초 동안 PONG이 없으면 연결을 종료합니다.', 'C/PONG'],
  'S/CHAT': ['채팅 수신', '미사용', '수신 형식만 선언되어 있습니다. 현재 서버는 채팅 메시지를 전송하지 않습니다.', 'C/CHAT']
}

export const descriptions = {
  name: '플레이어 닉네임', character: '캐릭터 번호', id: '플레이어 식별자', playerId: '플레이어 식별자',
  x: '가로 좌표', y: '세로 좌표', direction: '바라보는 방향', ready: '준비 완료 여부',
  loadingId: '로딩 회차 식별자', gameType: '미니게임 종류', pressedDirections: '현재 누른 방향키 집합',
  count: '직접 센 승객 수. 0 이상만 반영합니다.', t: 'PING 발송 시각 (ms)', text: '채팅 내용', from: '보낸 플레이어 ID',
  players: '참가자별 정보', player: '새로 입장한 플레이어', reason: '입장 거절 사유',
  hostId: '방장 ID', readyIds: '방장을 포함한 준비 완료 ID 목록', dogs: '돌진 개체 목록',
  lane: '0부터 시작하는 행 또는 열', phase: '경고 또는 돌진 단계', lives: '남은 생명', invulnerable: '무적 여부',
  passengers: '승객 목록', appearance: '승객 외형 번호', footX: '발 위치의 가로 좌표', footY: '발 위치의 세로 좌표',
  depthY: '승객 크기와 그리기 순서를 정하는 깊이', facingDirection: '승객이 바라보는 방향', standings: '참가자별 순위', rank: '등수',
  'S/GAME_MOVE_STATE.lives': '피하기의 남은 생명. 열차에서는 0입니다.',
  'S/GAME_MOVE_STATE.invulnerable': '피격 후 무적 여부. 열차에서는 false입니다.',
  'C/JOIN.name': '같은 로비에서 중복될 수 없는 닉네임입니다.',
  'C/JOIN.character': '클라이언트는 0을 보냅니다. 실제 캐릭터는 서버가 배정합니다.',
  'S/DOG_WAVE_STATE.id': '돌진 개체 ID', 'S/DOG_WAVE_STATE.direction': '진행 방향',
  'S/TRAIN_PASSENGERS.id': '승객 ID'
}

// 시나리오는 방의 초기 조건이다. 값을 편집한 뒤의 결과는 실제 수신 기록에서만 읽는다.
const presets = {
  'C/JOIN': [
    {label:'정상 입장', note:'빈 로비에서 본인에게 ID와 준비 목록을 보냅니다.', messages:['WELCOME','READY_STATE']},
    {label:'기존 방 입장', note:'본인에게 입장을 승인하고 기존 참가자 두부에게 알립니다.', scenario:'occupied', messages:['WELCOME','JOINED','READY_STATE']},
    {label:'이름 중복', note:'두부가 사용 중인 이름입니다. 이름을 바꾸면 입장할 수 있습니다.', scenario:'occupied', override:{name:'두부'}, reason:'NAME_TAKEN'},
    {label:'정원 초과', note:'4인 정원에 도달하면 이름 중복보다 FULL을 우선합니다.', scenario:'full', reason:'FULL'},
    {label:'경기 진행 중', note:'두 명이 로딩을 시작해 입장을 거절합니다.', scenario:'started', reason:'GAME_STARTED'}
  ],
  'C/READY': [
    {label:'준비 완료', note:'참가자의 준비 상태가 바뀌면 전원에게 새 목록을 보냅니다.', messages:['READY_STATE']},
    {label:'준비 해제', note:'준비한 참가자가 해제하면 방장만 준비 목록에 남습니다.', scenario:'ready', override:{ready:false}, messages:['READY_STATE']},
    {label:'상태 유지', note:'이미 준비된 참가자가 같은 값을 보내면 목록을 다시 보내지 않습니다.', scenario:'ready', ignored:true},
    {label:'방장 요청', note:'방장은 항상 준비 상태이므로 변경을 무시합니다.', scenario:'host', ignored:true}
  ],
  'C/MOVE': [
    {label:'로비 이동', note:'같은 방의 모찌에게만 위치를 전달합니다.', messages:['MOVED']},
    {label:'이동 범위 초과', note:'이동할 수 없는 좌표라 위치를 유지합니다. 로그에 OUTSIDE_WALK_AREA를 남깁니다.', override:{x:-1}, ignored:true},
    {label:'잘못된 방향', note:'Direction에 없는 NORTH는 해석할 수 없습니다.', override:{direction:'NORTH'}, invalid:true}
  ],
  'C/START_REQUEST': [
    {label:'정상 시작', note:'준비된 2인 방에서 방장이 요청하면 전원에게 회차와 게임을 알립니다.', messages:['LOAD_GAME']},
    {label:'인원 부족', note:'방장 혼자 시작하면 NOT_ENOUGH_PLAYERS를 기록합니다.', scenario:'solo', ignored:true},
    {label:'준비 미완료', note:'요청을 무시합니다. 상대가 준비하면 방장이 다시 요청해야 합니다.', scenario:'waiting', ignored:true},
    {label:'권한 없음', note:'일반 참가자의 시작 요청은 무시합니다.', scenario:'guest', ignored:true}
  ],
  'C/LOAD_COMPLETE': [
    {label:'로딩 완료', note:'튜토리얼 후 마지막 참가자가 완료하면 피하기 경기를 시작합니다.', messages:['START']},
    {label:'열차 로딩 완료', note:'각 참가자에게 START 직후 전체 승객 배치를 보냅니다. 긴 JSON과 송신 로그를 비교해 보세요.', scenario:'train', messages:['START','TRAIN_PASSENGERS']},
    {label:'제한 직전', note:'14,999ms에 마지막 참가자가 완료하면 시작합니다.', scenario:'before', messages:['START']},
    {label:'제한 시간 도달', note:'15,000ms에 도착하면 서버가 먼저 로딩을 취소하고 방장만 준비 상태로 둡니다.', scenario:'timeout', cancelled:true, messages:['LOADING_CANCELLED','READY_STATE']},
    {label:'중복 완료', note:'이미 완료한 방장이 다시 보내도 나머지 참가자를 기다립니다.', scenario:'duplicate', ignored:true},
    {label:'회차 불일치', note:'현재 1회차에 보낸 이전 회차의 완료를 무시합니다.', override:{loadingId:0}, ignored:true}
  ],
  'C/GAME_MOVE_INPUT': [
    {label:'방향키 입력', note:'피하기 경기에서 입력 후 시간을 100ms 진행해 최신 상태를 한 번 받습니다.', messages:['GAME_MOVE_STATE','DOG_WAVE_STATE']},
    {label:'키 해제', note:'빈 배열을 보내 이동을 멈춥니다.', override:{pressedDirections:[]}, messages:['GAME_MOVE_STATE','DOG_WAVE_STATE']},
    {label:'로비에서 입력', note:'경기 시작 전에는 이동 입력을 반영하지 않습니다.', scenario:'lobby', ignored:true}
  ],
  'C/TRAIN_COUNT': [
    {label:'정상 제출', note:'열차 경기 중 답을 보관합니다. 순위는 경기 종료 후에만 공개합니다.'},
    {label:'다른 경기', note:'피하기 경기에서는 답안을 무시하고 WRONG_GAME을 기록합니다.', scenario:'dodge', ignored:true},
    {label:'음수 제출', note:'음수는 무시하고 이전 유효 값을 유지합니다.', override:{count:-1}, ignored:true}
  ],
  'C/PONG': [{label:'연결 갱신', note:'입장한 세션의 마지막 응답 시각만 갱신합니다.'}],
  'C/CHAT': [{label:'채팅 미지원', note:'모든 단계에서 무시하므로 상대에게 전달되지 않습니다.', ignored:true}],
  'S/REJECT': ['NAME_TAKEN','FULL','GAME_STARTED'].map(reason =>
    ({label:reason, note:'입장 거절 사유를 검사합니다.', override:{reason}}))
}

function invalidExample(entry) {
  const body = {...entry.example}
  const missing = entry.fields[0]?.name
  if (missing) delete body[missing]
  else body.unknown = true
  const problem = missing ? missing + ' 필드를 생략했습니다.' : '정의에 없는 필드를 추가했습니다.'
  const note = problem + ' 실제 수신기는 오류를 기록하고 이 줄을 건너뜁니다.'
  return {label:missing ? '필드 누락' : '추가 필드', note, scenario:'base', body, invalid:true}
}

export function examples(entry) {
  const regular = presets[entry.key] ?? [{label:'정상 메시지', note:'수신 측 MessageCodec으로 해석합니다.'}]
  const cases = regular.map(item => ({scenario:'base', ...item, body:{...entry.example, ...item.override}}))
  return [...cases, invalidExample(entry)]
}
