import test from 'node:test';
import assert from 'node:assert/strict';
import {DatabaseSync} from 'node:sqlite';
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
import {mock,allow} from './mock.mjs';
import worker from '../src/worker.mjs';
const txt=p=>readFileSync(new URL(p,import.meta.url),'utf8');
const key='TT-'+'b'.repeat(64), device='c'.repeat(64), other='d'.repeat(64);
const hash=createHash('sha256').update(key).digest('hex');
const epoch=Math.floor(Date.now()/1000);
function setup(t){
 const db=new DatabaseSync(':memory:');t.after(()=>db.close());
 db.exec(txt('../migrations/0001_base.sql'));
 db.prepare('INSERT INTO licenses VALUES(?,?,?,?,?,?)').run(hash,'synthetic legacy license',epoch+3600,0,device,epoch-100);
 db.exec(txt('../migrations/0002_key_manager.sql'));
 db.exec(txt('../migrations/0003_private_license.sql'));
 const env={DB:mock(db),ADMIN_TOKEN:'synthetic-test-only-'.repeat(4),CLIENT_LIMIT:allow,KEY_LIMIT:allow,ADMIN_LIMIT:allow};
 async function call(path,data,admin=false){
  const res=await worker.fetch(new Request('https://test.invalid'+path,{method:'POST',headers:{'Content-Type':'application/json',...(admin?{Authorization:'Bearer '+env.ADMIN_TOKEN}:{})},body:JSON.stringify(data)}),env);
  return {http:res.status,...await res.json()};
 }
 return {db,env,call};
}
test('D1 migration preserves legacy device, expiry, and quota',async t=>{
 const {db,call}=setup(t);
 assert.equal(db.prepare('SELECT count(*) AS n FROM license_devices').get().n,1);
 assert.equal((await call('/v1/verify',{key,device_id:device})).expires_at,epoch+3600);
 assert.equal((await call('/v1/activate',{key,device_id:other})).reason,'device_mismatch');
 assert.equal((await call('/admin/reset-device',{key,device_id:device},true)).ok,true);
 assert.equal((await call('/v1/verify',{key,device_id:device})).reason,'device_mismatch');
 assert.equal((await call('/v1/activate',{key,device_id:other})).expires_at,epoch+3600);
 assert.equal(db.prepare('SELECT count(*) AS n FROM license_devices').get().n,1);
});
test('migrated key remains subject to lock, renewal and revocation',async t=>{
 const {call}=setup(t);
 assert.equal((await call('/admin/lock',{key})).http,401);
 assert.equal((await call('/admin/lock',{key},true)).ok,true);
 assert.equal((await call('/v1/verify',{key,device_id:device})).reason,'locked');
 assert.equal((await call('/admin/unlock',{key},true)).ok,true);
 assert.equal((await call('/admin/renew',{key,days:1},true)).ok,true);
 assert.equal((await call('/v1/verify',{key,device_id:device})).expires_at,epoch+3600+86400);
 assert.equal((await call('/admin/delete',{key},true)).ok,true);
 assert.equal((await call('/v1/verify',{key,device_id:device})).reason,'revoked');
});
test('R2 optional: authorized update request returns 503, denied stays denied',async t=>{
 const {env}=setup(t);
 for(const path of ['/v1/release/manifest','/v1/release/package']){
  for(const [id,status,reason] of [[device,503,'release_not_configured'],[other,403,'device_mismatch']]){
   const res=await worker.fetch(new Request('https://test.invalid'+path,{headers:{Authorization:'Bearer '+key,'x-device-id':id}}),env);
   assert.equal(res.status,status);assert.equal((await res.json()).reason,reason);
  }
 }
});
