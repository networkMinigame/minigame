// 로컬 문서 서버에서 예제를 실행한 뒤 실제 결과를 포함한 단일 HTML을 만든다.
import {readFile, writeFile} from 'node:fs/promises'
import {examples} from './web/guide.js'

const origin = 'http://127.0.0.1:' + Number(process.env.PROTOCOL_PORT ?? 8787)
const file = process.argv[2] ?? 'protocol.html'
const read = name => readFile(new URL('./web/' + name, import.meta.url), 'utf8')

async function capture(entry, choice) {
  const url = origin + '/api/run/' + entry.key + '/' + choice.scenario
  const response = await fetch(url, {
    method:'POST',
    headers:{origin, 'Content-Type':'application/json'},
    body:JSON.stringify(choice.body)
  })
  if (response.status !== (choice.invalid ? 422 : 200)) {
    throw new Error(entry.key + ' ' + choice.label + ' HTTP ' + response.status)
  }
  return response.json()
}

async function snapshot() {
  const catalog = await (await fetch(origin + '/api/catalog')).json()
  const runs = {}
  for (const entry of catalog) {
    runs[entry.key] = []
    for (const choice of examples(entry)) runs[entry.key].push(await capture(entry,choice))
  }
  return JSON.stringify({origin,catalog,runs}).replaceAll('<','\\u003c')
}

async function standalone() {
  const data = await snapshot()
  const css = await read('style.css')
  const scripts = await Promise.all(['guide.js','diagrams.js','app.js'].map(read))
  const code = scripts.join('\n').replace(/^import .*$/gm,'').replace(/^export /gm,'')
  const cat = await (await fetch(origin + '/cat.png')).arrayBuffer()
  return (await read('index.html'))
    .replaceAll('/cat.png','data:image/png;base64,' + Buffer.from(cat).toString('base64'))
    .replace('<link rel="stylesheet" href="/style.css">', () => '<style>'+css+'</style>')
    .replace('<script type="module" src="/app.js"></script>', () =>
      '<script type="module">window.protocolSnapshot = '+data+'\n'+code+'</script>')
}

await writeFile(file, await standalone(), {flag:'wx'})
console.log(file)
