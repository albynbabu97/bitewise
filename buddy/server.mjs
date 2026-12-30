import {createServer} from 'node:http'
import {randomBytes,createHash} from 'node:crypto'
import {DatabaseSync} from 'node:sqlite'
const db=new DatabaseSync(process.env.DB||'/data/buddy.sqlite')
db.exec('CREATE TABLE IF NOT EXISTS pairs(id INTEGER PRIMARY KEY,owner TEXT UNIQUE,guest TEXT UNIQUE,invite TEXT UNIQUE,expires INTEGER,a TEXT,b TEXT,updated INTEGER)')
const token=()=>randomBytes(24).toString('hex')
const hash=s=>createHash('sha256').update(s).digest('hex')
const run=(sql,...args)=>db.prepare(sql).run(...args)
const one=(sql,...args)=>db.prepare(sql).get(...args)
let requests=0
setInterval(()=>{requests=0},60000).unref()
const server=createServer(async(req,res)=>{
 const send=(status,obj={})=>{
  res.writeHead(status,{'content-type':'application/json','cache-control':'no-store'})
  res.end(JSON.stringify(obj))
 }
 if(req.method!=='POST')return send(405)
 if(++requests>600)return send(429)
 try{
  let raw=''
  req.setEncoding('utf8')
  for await(const chunk of req){raw+=chunk;if(raw.length>2048)return send(413)}
  const data=JSON.parse(raw),now=Date.now()
  run('DELETE FROM pairs WHERE (guest IS NULL AND expires<?) OR updated<?',now,now-90*86400000)
  if(req.url==='/create'){
   if(one('SELECT count(*) AS n FROM pairs').n>=1000)return send(429)
   const owner=token(),invite=token()
   run('INSERT INTO pairs(owner,invite,expires,updated) VALUES(?,?,?,?)',hash(owner),hash(invite),now+86400000,now)
   return send(200,{token:owner,invite})
  }
  if(req.url==='/join'){
   const guest=token()
   if(!run('UPDATE pairs SET guest=?,invite=NULL,updated=? WHERE invite=? AND guest IS NULL AND expires>?',hash(guest),now,hash(data.invite),now).changes)return send(404)
   return send(200,{token:guest})
  }
  const key=hash(data.token)
  const pair=one('SELECT * FROM pairs WHERE owner=? OR guest=?',key,key)
  if(!pair)return send(404)
  if(req.url==='/leave'){
   run('DELETE FROM pairs WHERE id=?',pair.id)
   return send(200)
  }
  if(req.url!=='/sync')return send(404)
  const {name,month,used,limit,streak,days}=data
  if(typeof name!=='string'||name.length>32||!/^\d{4}-(0[1-9]|1[012])$/.test(month)||![used,limit,streak,days].every(n=>Number.isInteger(n)&&n>=0&&n<=1000000)||limit<1||limit>12)return send(400)
  const owner=pair.owner===key
  const summary=JSON.stringify({name,month,used,limit,streak,days,updated:now})
  run(owner?'UPDATE pairs SET a=?,updated=? WHERE id=?':'UPDATE pairs SET b=?,updated=? WHERE id=?',summary,now,pair.id)
  send(200,{paired:!!pair.guest,peer:JSON.parse(owner?pair.b:pair.a)})
 }catch{send(400)}
})
server.listen(Number(process.env.PORT||8080))
