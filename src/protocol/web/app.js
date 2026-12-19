import { guide, descriptions, examples } from './guide.js'
import { renderDiagram } from './diagrams.js'

const $ = id => document.getElementById(id)
const svg = path => `<svg viewBox="0 0 24 24"><path d="${path}"/></svg>`
const copy = svg('M8 8h12v13H8z M4 16V4h12')
const arrow = svg('M5 12h14m-6-6 6 6-6 6')
const link = svg('M10 13a5 5 0 0 0 7 0l3-3a5 5 0 0 0-7-7l-2 2M14 11a5 5 0 0 0-7 0l-3 3a5 5 0 0 0 7 7l2-2')
const clean = value => String(value).replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;')
const pretty = value => JSON.stringify(value, null, 2)
const catalog = new Map()
const snapshot = window.protocolSnapshot
let entry, client, choices, current, revision = 0, resultText, toastTimer

function applyTheme(theme) {
  const dark = theme === 'dark'
  document.documentElement.dataset.theme = theme
  const label = dark ? '라이트 모드' : '다크 모드'
  const icon = dark
    ? svg('M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.4 1.4m11.2 11.2L19 19M5 19l1.4-1.4M17.6 6.4L19 5M17 12a5 5 0 1 1-10 0 5 5 0 0 1 10 0')
    : svg('M20.5 14A9 9 0 0 1 10 3.5 9 9 0 1 0 20.5 14Z')
  $('theme').innerHTML = icon + '<span>' + label + '</span>'
  $('theme').title = label + '로 전환'
  $('theme').setAttribute('aria-label', $('theme').title)
}

function initTheme() {
  const key = 'networkgame.protocol.theme'
  let theme = 'dark'
  try {
    if (localStorage.getItem(key) === 'light') theme = 'light'
  } catch { /* 저장소 사용이 제한된 환경에서는 기본 테마를 쓴다. */ }
  applyTheme(theme)
  $('theme').onclick = () => {
    theme = theme === 'dark' ? 'light' : 'dark'
    applyTheme(theme)
    try { localStorage.setItem(key,theme) } catch { /* 현재 탭에만 적용한다. */ }
  }
}

function messageLink(key) {
  const [title] = guide[key]
  return `<a href="#${key}" class="msg ${key[0]}" title="${title}">${key.slice(2)}${arrow}</a>`
}

function fieldNames(fields) {
  return fields.flatMap(f => [f.name, ...fieldNames(f.children)])
}

function renderMenu() {
  const query = $('search').value.trim().toLowerCase()
  const matches = [...catalog.values()].filter(({key,fields}) =>
    [key, guide[key][0], ...fieldNames(fields)].join(' ').toLowerCase().includes(query))
  $('messages').innerHTML = ['C','S'].map(side => {
    const items = matches.filter(item => item.key[0] === side)
    if (!items.length) return ''
    const label = side === 'C' ? '클라이언트 → 서버' : '서버 → 클라이언트'
    return `<h3>${label}<small>${items.length}</small></h3>` + items.map(({key}) =>
      `<a href="#${key}" class="${side}" title="${guide[key][0]}" aria-current="${key === entry?.key}">
         ${arrow}${key.slice(2)}</a>`).join('')
  }).join('') || '<p>검색 결과가 없습니다.</p>'
}

function fieldRow({name, type, values=[], children=[], desc}) {
  const description = desc ?? descriptions[entry.key+'.'+name] ?? descriptions[name]
  const options = values.map(value => `<code>${value}</code>`).join(' ')
  const nested = children.length ? `<details><summary>하위 필드 ${children.length}개</summary>${children.map(fieldRow).join('')}</details>` : ''
  return `<div class="field"><div><strong>${name}</strong><small>${clean(type)}</small><b>필수</b></div>
    <p>${description}</p>${options}${nested}</div>`
}

function renderArticle() {
  const [title, phase, summary, rules] = guide[entry.key]
  const type = entry.key.slice(2)
  const direction = client ? '클라이언트 → 서버' : '서버 → 클라이언트'
  $('heading').innerHTML = `<div class="path ${entry.key[0]}"><b>${direction}</b><span>/</span>${phase}</div>
    <h1>${type}<button class="icon" id="permalink" aria-label="문서 링크 복사" title="문서 링크 복사">${link}</button></h1>
    <h2>${title}</h2><p>${summary}</p>`
  $('permalink').onclick = () => copyText(location.href.split('#')[0] + '#' + entry.key)
  $('fields').innerHTML = [fieldRow({name:'type',type:'String',desc:`메시지 구분값은 <code>"${type}"</code>입니다.`}),
    ...entry.fields.map(fieldRow)].join('')
  $('rules').innerHTML = client ? processingRules() :
    '<h2>수신 형식 검사</h2>' +
    caseGroup('정상 형식', choices.filter(c => !c.invalid), 'normal') +
    caseGroup('형식 오류', choices.filter(c => c.invalid), 'exception') +
    '<h2>관련 메시지</h2>' + messageLink(rules)
}

function caseOutcome(item) {
  if (!client) return item.invalid ? '디코딩 오류' : '디코딩 성공'
  if (item.invalid) return '형식 오류 · 미전송'
  if (item.ignored) return '무시 · 응답 없음'
  if (item.reason) return 'REJECT · ' + item.reason
  return item.messages?.join(' · ') ?? '즉시 응답 없음'
}

function caseRow(item) {
  const index = choices.indexOf(item)
  return `<button type="button" class="caseRow" data-case="${index}">
    <span><strong>${item.label}</strong><small>${caseOutcome(item)}</small></span>
    <span>${item.note}</span>${arrow}</button>`
}

function caseGroup(label, items, tone) {
  if (!items.length) return ''
  return `<div class="caseGroup ${tone}"><h3>${label}<small>${items.length}</small></h3>${items.map(caseRow).join('')}</div>`
}

function processingRules() {
  const normal = choices.filter(c => !c.reason && !c.ignored && !c.invalid && !c.cancelled)
  const exceptions = choices.filter(c => !normal.includes(c))
  const related = new Set(choices.flatMap(c => c.reason ? ['REJECT'] : c.messages ?? []))
  if (entry.key === 'C/TRAIN_COUNT') related.add('GAME_RESULT')
  if (entry.key === 'C/PONG') related.add('PING')
  return `<h2>서버 처리 <small>항목을 선택해 실행해 보세요</small></h2>` +
    caseGroup('정상 처리', normal, 'normal') + caseGroup('예외 처리', exceptions, 'exception') +
    `<div class="related">${[...related].map(key => messageLink('S/'+key)).join('')}</div>`
}

function chooseRule(event) {
  const row = event.target.closest('button[data-case]')
  if (!row) return
  $('preset').selectedIndex = Number(row.dataset.case)
  selectCase()
  $('run').focus({preventScroll:true})
  const panel = document.querySelector('.panel')
  if (getComputedStyle(panel.parentElement).position !== 'sticky') panel.scrollIntoView({block:'start'})
}

function navigate() {
  if ($('large').open) closeLarge()
  const [key, query] = location.hash.slice(1).split('?')
  const diagram = ['flows','architecture'].includes(key)
  entry = diagram ? null : catalog.get(key) ?? catalog.get('C/JOIN')
  revision++
  toggleMenu(false)
  $('detail').hidden = diagram
  $('flows').hidden = !diagram
  $('reference').classList.toggle('active',!diagram)
  $('flowLink').classList.toggle('active',key === 'flows')
  $('classLink').classList.toggle('active',key === 'architecture')
  renderMenu()
  if (diagram) {
    const title = key === 'flows' ? '통신 흐름' : '아키텍처'
    window.scrollTo(0,0)
    renderDiagram($('flows'), key, title, enlarge, query)
    document.title = title + ' · 냥글냥글 난장판'
    return
  } else {
    client = entry.key.startsWith('C/')
    document.title = entry.example.type + ' · 냥글냥글 난장판'
    $('reference').href = '#' + entry.key
    choices = examples(entry)
    renderArticle()
    initPanel()
    if (query && !snapshot) loadSharedInput(new URLSearchParams(query))
    const selected = $('messages').querySelector('[aria-current=true]')
    if (selected) selected.scrollIntoView({block:'nearest'})
  }
  window.scrollTo(0,0)
}

function initPanel() {
  $('playTitle').textContent = client ? '메시지 실행' : '수신 메시지 검사'
  $('mode').textContent = snapshot ? '오프라인 예제' : client ? 'TCP' : 'MessageCodec'
  $('preset').replaceChildren(...choices.map(({label},i) => new Option(label,i)))
  $('footnote').textContent = client
    ? '실행마다 새 로컬 방이 열립니다. 수신 결과는 연결별로 묶고 준비 단계의 메시지와 로그는 제외합니다.'
    : '서버에 전송하지 않고 게임의 MessageCodec으로 읽고 다시 인코딩합니다.'
  if (snapshot) $('footnote').textContent = '저장된 예제입니다. 새 입력은 로컬 실행기(' + snapshot.origin + ')에서 확인하세요.'
  selectCase()
}

function loadSharedInput(params) {
  const index = Number(params.get('case'))
  if (!Number.isInteger(index) || !choices[index] || !params.has('input')) return
  $('preset').selectedIndex = index
  selectCase()
  setEditor(true)
  $('editor').value = params.get('input')
  resetResult(true)
}

function openLocalRunner() {
  const params = new URLSearchParams({case:$('preset').value, input:inputText()})
  window.open(snapshot.origin+'/#'+entry.key+'?'+params,'_blank','noopener')
}

function selectCase() {
  document.querySelector('.panel').scrollTop = 0
  current = choices[$('preset').selectedIndex]
  for (const row of $('rules').querySelectorAll('[data-case]')) {
    row.setAttribute('aria-pressed', Number(row.dataset.case) === $('preset').selectedIndex)
  }
  $('note').textContent = current.note
  $('editor').value = pretty(current.body)
  $('form').replaceChildren(...entry.fields.map(makeInput))
  const simple = client && entry.fields.length && !entry.fields.some(f => f.children.length)
  const rawOnly = !simple || !!current.invalid
  $('formTab').hidden = rawOnly
  setEditor(rawOnly)
  resetResult()
  if (snapshot) {
    const saved = snapshot.runs[entry.key][$('preset').selectedIndex]
    if (saved.error) showError('저장된 형식 오류', saved.error)
    else {
      showExecution(saved)
      $('resultTitle').textContent = '저장된 결과'
    }
  }
}

function makeInput(field) {
  const label = document.createElement('label')
  label.textContent = field.name
  const options = field.type === 'boolean' ? ['true','false'] : field.values
  const input = document.createElement(options.length && !field.type.includes('<') ? 'select' : 'input')
  if (input.tagName === 'SELECT') input.replaceChildren(...options.map(v => new Option(v)))
  if (['int','double','long'].includes(field.type)) {
    input.type = 'number'
    input.step = field.type === 'double' ? 'any' : 1
  }
  input.name = field.name
  label.append(input)
  return label
}

function fillForm() {
  const data = JSON.parse($('editor').value)
  for (const f of entry.fields) {
    const input = $('form').querySelector('[name="'+f.name+'"]')
    input.value = Array.isArray(data[f.name]) ? JSON.stringify(data[f.name]) : data[f.name]
    if (input.value === '' && data[f.name] !== '') throw Error()
  }
  if (data.type !== entry.example.type || JSON.stringify({...data,...formValue()}) !== JSON.stringify(data) ||
    Object.keys(data).length !== entry.fields.length + 1) throw Error()
}

function formValue() {
  const data = {type:entry.example.type}
  for (const f of entry.fields) {
    const {value} = $('form').querySelector('[name="'+f.name+'"]')
    data[f.name] = f.type === 'String' || f.type === 'Direction' ? value : JSON.parse(value)
  }
  return data
}

function setEditor(raw) {
  try {
    if (!raw) fillForm()
    else if (!$('form').hidden && !$('formTab').hidden && $('editor').hidden) {
      $('editor').value = pretty(formValue())
    }
  } catch {
    notify('입력 형식을 확인해 주세요.')
    return
  }
  $('form').hidden = raw
  $('editor').hidden = !raw
  $('formTab').classList.toggle('on',!raw)
  $('jsonTab').classList.toggle('on',raw)
}

function inputText() {
  return $('editor').hidden ? pretty(formValue()) : $('editor').value
}

function code(value) {
  const escaped = clean(pretty(value))
  const tokens = /&quot;(?:\\&quot;|(?!(?:&quot;)).)*?&quot;(?=\s*:)?|\b(?:true|false|null)\b|-?\d+(?:\.\d+)?/g
  return '<pre>' + escaped.replace(tokens, (part, i) => {
    const kind = part.startsWith('&quot;') ? (escaped[i+part.length] === ':' ? 'key' : 'string') : 'number'
    return `<span class="${kind}">${part}</span>`
  }) + '</pre>'
}
function showResult(title,status,html,copyValue,tone='') {
  $('resultTabs').hidden = true
  $('resultTabs').replaceChildren()
  $('output').scrollTop = 0
  $('expand').hidden = !copyValue
  $('resultTitle').textContent = title
  $('status').textContent = status
  $('status').className = tone
  $('output').innerHTML = html
  resultText = copyValue
  $('copyResult').hidden = !copyValue
}

function resetResult(edited = false) {
  revision++
  $('run').disabled = false
  $('run').innerHTML = svg('M6 4v16l14-8z') + (client ? '전송하기' : '디코딩 검사') + '<kbd>Ctrl ↵</kbd>'
  if (snapshot) $('run').textContent = '이 입력으로 로컬 실행기 열기 ↗'
  if (!client && !snapshot) {
    showResult('검사 전', '', '<p>편집한 JSON을 게임 클라이언트에서 읽을 수 있는지 검사합니다.</p>')
    return
  }
  if (snapshot) {
    showResult('입력 변경', '', '<p>로컬 실행기에서 전송하거나 예제를 초기화해 저장된 결과를 확인하세요.</p>')
    return
  }
  const example = !edited && responseExample()
  const notice = '<p>전송하면 이곳에 수신 결과와 실제 서버 로그가 표시됩니다.</p>'
  if (!example) {
    showResult('실행 전', '', notice)
  } else {
    showResult('응답 형식 예시', '실행 전',code(example), pretty(example))
  }
}

function responseExample() {
  if (current.reason) return {type:'REJECT',reason:current.reason}
  const type = current.messages?.[0]
  return type && catalog.get('S/'+type).example
}

function renderLogs(logs) {
  return `<div class="logs">${logs.map(line =>
    `<div><time>${clean(line.time)}</time> <b>${clean(line.level)}</b> ${clean(line.source)}<p>${clean(line.message)}</p></div>`
  ).join('')}</div>`
}

function receivedMessages(events) {
  return events.map(({recipient,message}) =>
    `<details open><summary>${clean(message.type)}<small>→ ${clean(recipient)}</small></summary>${code(message)}</details>`
  ).join('') || '<p>이번 실행에서 받은 메시지가 없습니다.</p>'
}

function resultTabs(pages) {
  $('resultTabs').hidden = false
  const buttons = pages.map(({label}, index) => {
    const button = document.createElement('button')
    button.textContent = label
    button.onclick = () => {
      buttons.forEach((b,i) => b.setAttribute('aria-pressed', i === index))
      $('output').innerHTML = pages[index].html
      $('output').scrollTop = 0
      resultText = pretty(pages[index].data)
    }
    return button
  })
  $('resultTabs').replaceChildren(...buttons)
  buttons[0].click()
}

function executionStatus(events) {
  const rejection = events.find(e => e.message.type === 'REJECT')
  if (rejection) return ['거절 · ' + rejection.message.reason, 'bad']
  if (events.some(e => e.message.type === 'LOADING_CANCELLED')) return ['로딩 취소', 'bad']
  if (events.length === 0) return ['즉시 응답 없음', 'quiet']
  return ['정상 · 수신 ' + events.length + '건', 'ok']
}

function showExecution(data) {
  if (!client) {
    showResult('디코딩 결과','성공',code(data.decoded),pretty(data.decoded),'ok')
    return
  }
  const [status,tone] = executionStatus(data.events)
  showResult('실행 결과',status,'',pretty(data),tone)
  resultTabs([
    {label:'수신 '+data.events.length, html:receivedMessages(data.events), data:data.events},
    {label:'서버 로그 '+data.logs.length, html:renderLogs(data.logs), data:data.logs},
    {label:'전송 JSON', html:code(data.sent), data:data.sent}
  ])
}

let originalPosition
function enlarge(element, title) {
  originalPosition = document.createElement('div')
  originalPosition.className = element.className
  originalPosition.style.height = element.offsetHeight + 'px'
  originalPosition.setAttribute('aria-hidden','true')
  element.replaceWith(originalPosition)
  $('largeTitle').textContent = title
  $('large').append(element)
  $('large').showModal()
}

function closeLarge() {
  if (!originalPosition) return
  originalPosition.replaceWith($('large').lastElementChild)
  originalPosition = null
  $('large').close()
}

function showError(title,error) {
  showResult(title,'',`<p class="bad">${clean(error)}</p>`,error)
}

async function execute() {
  if ($('run').disabled) return
  let body
  try {
    if (snapshot) return openLocalRunner()
    body = inputText()
    JSON.parse(body)
  } catch (e) {
    showError('입력 오류 · 미전송', 'JSON 형식을 확인해 주세요. ' + e.message)
    return
  }
  const request = ++revision
  $('run').disabled = true
  showResult('실행 중','', '<p>처리 결과를 기다리고 있습니다.</p>')
  try {
    const response = await fetch('/api/run/'+entry.key+'/'+current.scenario, {
      method:'POST', headers:{'Content-Type':'application/json'}, body
    })
    const data = await response.json()
    if (revision !== request) return
    if (response.ok) showExecution(data)
    else showError(response.status === 422 ? (client ? '형식 오류 · 미전송' : '디코딩 오류') : '실행 오류',data.error)
  } catch {
    if (revision === request) showError('연결 오류','로컬 문서 서버가 실행 중인지 확인해 주세요.')
  } finally {
    if (revision === request) {
      $('run').disabled = false
      $('result').scrollIntoView({block:'nearest'})
    }
  }
}

function notify(message) {
  clearTimeout(toastTimer)
  $('toast').textContent = message
  $('toast').hidden = false
  toastTimer = setTimeout(() => $('toast').hidden = true,2200)
}

async function copyText(value) {
  try {
    await navigator.clipboard.writeText(value)
    notify('복사했습니다.')
  } catch {
    notify('클립보드 권한을 확인해 주세요.')
  }
}

function toggleMenu(open) {
  const wasOpen = document.body.classList.contains('open')
  document.body.classList.toggle('open',open)
  document.querySelector('main').inert = open
  $('menu').setAttribute('aria-expanded',open)
  $('menu').textContent = open ? '×' : '☰'
  $('shade').hidden = !open
  if (open) $('search').focus({preventScroll:true})
  else if (wasOpen) $('menu').focus({preventScroll:true})
}

function bindEvents() {
  $('classLink').onclick = () => {
    if (location.hash === '#architecture') window.scrollTo(0,0)
  }
  $('rules').onclick = chooseRule
  $('expand').innerHTML = svg('M4 9V4h5m6 0h5v5M4 15v5h5m6 0h5v-5')
  $('expand').onclick = () => enlarge($('result'),entry.example.type+' · '+$('resultTitle').textContent)
  $('closeLarge').onclick = closeLarge
  $('large').oncancel = e => { e.preventDefault(); closeLarge() }
  $('reset').innerHTML = svg('M4 4v6h6M5 9a8 8 0 1 1 0 7')
  $('copyInput').innerHTML = $('copyResult').innerHTML = copy
  $('reset').onclick = selectCase
  $('copyInput').onclick = () => {
    try { copyText(inputText()) } catch { notify('입력 형식을 확인해 주세요.') }
  }
  $('copyResult').onclick = () => copyText(resultText)
  $('search').oninput = renderMenu
  $('preset').onchange = selectCase
  $('run').onclick = execute
  $('formTab').onclick = () => setEditor(false)
  $('jsonTab').onclick = () => setEditor(true)
  $('form').oninput = $('editor').oninput = () => resetResult(true)
  $('menu').onclick = () => toggleMenu(!document.body.classList.contains('open'))
  matchMedia('(max-width:1023px)').onchange = () => toggleMenu(false)
  $('shade').onclick = () => toggleMenu(false)
  document.querySelector('header').addEventListener('click', e => {
    if (e.target.closest('a')) toggleMenu(false)
  })
  $('messages').onclick = event => {
    if (event.target.closest('a')) toggleMenu(false)
  }
  window.onhashchange = navigate
  window.onkeydown = e => {
    if ($('large').open) return
    if (e.key === 'Escape') toggleMenu(false)
    if (e.key === '/' && !e.target.matches('input,textarea,select')) {
      e.preventDefault()
      if ($('menu').offsetWidth) toggleMenu(true)
      else $('search').focus()
    }
    if (e.key === 'Enter' && e.target === $('search')) {
      if (!e.isComposing) $('messages').querySelector('a')?.click()
      return
    }
    if (e.key === 'Enter' && (e.ctrlKey || e.metaKey) && entry && !document.body.classList.contains('open')) execute()
  }
}

async function start() {
  try {
    const messages = snapshot?.catalog ?? await (await fetch('/api/catalog')).json()
    if (snapshot) document.querySelector('.local').textContent = '오프라인 문서 · 저장된 예제'
    for (const item of messages) catalog.set(item.key,item)
    bindEvents()
    navigate()
    $('loading').hidden = true
  } catch (error) {
    $('loading').textContent = '문서를 불러오지 못했습니다. ' + error.message
    console.error(error)
  }
}
initTheme()
start()
