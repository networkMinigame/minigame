// protocolDocs 실행 중 node src/protocol/check.mjs 로 게임 연결과 로그 분리를 확인한다.
import assert from 'node:assert/strict'
import {guide, descriptions, examples} from './web/guide.js'

const origin = 'http://127.0.0.1:' + Number(process.env.PROTOCOL_PORT ?? 8787)
const catalog = await (await fetch(origin + '/api/catalog')).json()
const samples = new Map(catalog.map(({key, example}) => [key, example]))

async function run(key, scenario = 'base', body = samples.get(key), expected = 200) {
  const response = await fetch(origin + '/api/run/' + key + '/' + scenario, {
    method: 'POST',
    headers: {origin, 'Content-Type': 'application/json'},
    body: JSON.stringify(body)
  })
  const result = await response.json()
  assert.equal(response.status, expected, [key, scenario, result.error].join(' '))
  return result
}

assert.deepEqual(Object.keys(guide).sort(), [...samples.keys()].sort())

function checkFields(key, fields) {
  for (const field of fields) {
    assert.ok(descriptions[key+'.'+field.name] ?? descriptions[field.name], key+' '+field.name)
    checkFields(key, field.children)
  }
}

function verifyLoading(result, choice, title) {
  for (const recipient of ['두부','나']) {
    const received = result.events.filter(e => e.recipient === recipient).map(e => e.message)
    assert.deepEqual(received.map(m => m.type), choice.messages, title)
    if (choice.scenario === 'timeout') {
      assert.equal(received[0].loadingId, choice.body.loadingId)
      assert.deepEqual(received[1].readyIds, [0])
    }
    if (choice.scenario === 'train') {
      assert.equal(received[1].players.length, 2)
      assert.ok(received[1].players.every(p => p.passengers.length > 1))
    }
  }
}

let cases = 0
for (const entry of catalog) {
  const {key} = entry
  checkFields(key, entry.fields)
  for (const choice of examples(entry)) {
    const {scenario, body, invalid, reason, messages = []} = choice
    const result = await run(key, scenario, body, invalid ? 422 : 200)
    const title = key+' '+choice.label
    cases++
    if (invalid) {
      assert.ok(result.error && !result.sent && !result.logs && !result.events, title)
    } else if (key.startsWith('S/')) {
      assert.deepEqual(result.decoded, body, title)
    } else {
      assert.deepEqual(result.sent, body, title)
      const types = new Set(result.events.map(e => e.message.type))
      assert.deepEqual(types, new Set(reason ? ['REJECT'] : messages), title)
      if (reason) assert.equal(result.events[0].message.reason, reason, title)
      assert.equal(result.logs.filter(line => line.source === 'ReadHandler').length, 1, title)
      assert.equal(result.logs.filter(line => line.source === 'WriteHandler').length, result.events.length, title)
      if (key === 'C/LOAD_COMPLETE' && messages.length) verifyLoading(result, choice, title)
    }
  }
}

for (const [key, sample] of samples) {
  const invalid = {...sample, unexpected: 1}
  const error = await run(key, 'base', invalid, 422)
  assert.ok(error.error && !error.events && !error.logs)
}

for (const [scenario, reason] of [['occupied','NAME_TAKEN'], ['full','FULL'], ['started','GAME_STARTED']]) {
  const result = await run('C/JOIN', scenario, {...samples.get('C/JOIN'), name:'두부'})
  assert.deepEqual(result.events, [{recipient:'나', message:{type:'REJECT', reason}}])
  assert.ok(result.logs.some(line => line.message.includes(reason)))
}

const move = await run('C/MOVE')
assert.deepEqual(move.events.map(e => [e.recipient, e.message.type]), [['모찌','MOVED']])
for (const [key, scenario, reason] of [
  ['C/START_REQUEST','guest','NOT_HOST'],
  ['C/START_REQUEST','waiting','NOT_ALL_READY'],
  ['C/START_REQUEST','solo','NOT_ENOUGH_PLAYERS'],
  ['C/TRAIN_COUNT','dodge','WRONG_GAME'],
  ['C/LOAD_COMPLETE','duplicate','중복'],
  ['C/LOAD_COMPLETE','timeout','로딩 시간 초과']
]) {
  const result = await run(key, scenario)
  assert.ok(result.logs.some(line => line.message.includes(reason)), reason)
}
const input = await run('C/GAME_MOVE_INPUT')
assert.deepEqual(input.events[0].message, samples.get('S/GAME_MOVE_STATE'))
assert.deepEqual(input.events[1].message, samples.get('S/DOG_WAVE_STATE'))

const names = ['첫째', '둘째', '셋째', '넷째']
await Promise.all(names.map(async name => {
  const result = await run('C/JOIN', 'occupied', {type:'JOIN', name, character:0})
  assert.ok(result.events.some(e => e.recipient === '나' && e.message.type === 'WELCOME'))
  assert.ok(result.events.some(e => e.recipient === '두부' && e.message.type === 'JOINED'))
  const log = JSON.stringify(result.logs)
  assert.ok(log.includes(name))
  assert.ok(names.every(other => other === name || !log.includes(other)))
}))
console.log(samples.size + '개 메시지, ' + cases + '개 예제의 코덱, TCP 전송, 예외 처리와 동시 실행 기록을 확인했습니다.')
