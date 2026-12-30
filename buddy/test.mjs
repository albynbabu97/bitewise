import assert from 'node:assert/strict'
import {spawn} from 'node:child_process'
const child=spawn(process.execPath,['server.mjs'],{env:{...process.env,DB:':memory:',PORT:'18080'}})
const call=async(route,data={},status=200)=>{
 const r=await fetch('http://127.0.0.1:18080/'+route,{method:'POST',body:JSON.stringify(data)})
 assert.equal(r.status,status)
 return r.json()
}
try{
 for(let n=0;;n++){try{await fetch('http://127.0.0.1:18080');break}catch(e){if(n>50)throw e;await new Promise(r=>setTimeout(r,100))}}
 const a=await call('create'),b=await call('join',{invite:a.invite})
 await call('join',{invite:a.invite},404)
 const summary={month:'2027-01',name:'A',limit:2,used:1,days:7,streak:4,meal:'private'}
 await call('sync',{...summary,token:'invalid'},404)
 await call('sync',{...summary,token:a.token})
 const {peer}=await call('sync',{...summary,name:'B',token:b.token})
 assert.equal(peer.name,'A')
 assert.equal(peer.meal,undefined)
 assert.equal((await call('sync',{...summary,token:a.token})).peer.name,'B')
 await call('leave',{token:b.token})
 await call('sync',{...summary,token:a.token},404)
 console.log('Buddy pairing, privacy, sync and disconnect passed')
}finally{child.kill()}
