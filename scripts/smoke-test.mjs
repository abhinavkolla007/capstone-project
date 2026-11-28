import fs from 'node:fs';
import assert from 'node:assert/strict';
const env=Object.fromEntries(fs.readFileSync('.env','utf8').trim().split('\n').map(line=>{const at=line.indexOf('=');return [line.slice(0,at),line.slice(at+1)];}));
const origin=process.env.PLATFORM_URL||'http://127.0.0.1:5173';
let token;
async function request(path,method='GET',body){const response=await fetch(origin+'/api'+path,{method,headers:{...(token?{Authorization:'Bearer '+token}:{}),...(body?{'Content-Type':'application/json'}:{})},body:body?JSON.stringify(body):undefined,signal:AbortSignal.timeout(15000)});const text=await response.text();let data;try{data=JSON.parse(text);}catch{throw new Error(path+' returned non-JSON HTTP '+response.status);}if(!response.ok)throw new Error(path+' HTTP '+response.status+': '+(data.detail||data.title));return data;}
const auth=await request('/auth/login','POST',{email:env.BOOTSTRAP_EMAIL,password:env.BOOTSTRAP_PASSWORD});token=auth.accessToken;assert.equal(auth.user.role,'ADMIN');
const services=await request('/services');assert.ok(services.length>=6);
const review=services.filter(s=>s.source==='DEMO');assert.equal(review.length,3);assert.ok(review.every(s=>s.slo));
const payment=services.find(s=>s.metricName==='payment-service');
if(process.argv.includes('--exercise')){
 for(const kind of ['AVAILABILITY','LATENCY']){const existing=await request('/slo/'+payment.id);if(!existing.some(s=>s.kind===kind&&s.status==='ACTIVE')){const proposal=await request('/slo/generate/'+payment.id,'POST',{historyDays:30,kind,useReviewBaseline:true});assert.equal(proposal.trainingSource,'DEMO');await request(`/slo/${payment.id}/${proposal.id}/approve`,'PUT');}}
 await request(`/demo/services/${payment.id}/fault`,'POST',{mode:'errors'});
 console.log('Activated explicitly labeled review-derived objectives for the live payment demo and enabled a five-minute HTTP failure scenario.');
}
if(process.argv.includes('--recover'))await request(`/demo/services/${payment.id}/fault`,'POST',{mode:'normal'});
for(const s of services){console.log(JSON.stringify({name:s.name,source:s.source,quality:s.telemetry?.quality,requests:s.telemetry?.requests,health:s.evaluation?.health,p95:s.telemetry?.p95,burn:s.evaluation?.burnRate}));}
const alerts=await request('/alerts');console.log('Login, service catalog, approved review SLOs, and alerts verified. Alerts:',alerts.length);
if(process.argv.includes('--assert-live')){
 const live=services.filter(s=>s.enabled&&s.source==='PROMETHEUS'&&['user-service','order-service','payment-service'].includes(s.metricName));assert.equal(live.length,3,'The three bundled live services must be enabled');assert.ok(live.every(s=>s.telemetry?.quality==='VALID'&&s.telemetry.requests>0),'Bundled live services must have measured requests');console.log('All three bundled live services have valid measured telemetry.');
}
if(process.argv.includes('--assert-fault')){
 assert.ok(payment.evaluation?.burnRate>2,'Payment burn must exceed warning threshold');assert.ok(alerts.some(a=>a.serviceId===payment.id&&a.condition==='BURN'&&a.status!=='RESOLVED'),'Payment must have an active burn alert');console.log('Live injected HTTP failures caused measurable SLO burn and an active alert.');
}
if(process.argv.includes('--assert-recovered')){
 assert.ok(payment.telemetry?.quality==='VALID'&&payment.telemetry.requests>0&&payment.telemetry.failures===0,'Payment must have a healthy measured request window');
 assert.ok(payment.evaluation?.burnRate!=null&&payment.evaluation.burnRate<2,'Recent payment burn must recover below the warning threshold');
 assert.ok(!alerts.some(a=>a.serviceId===payment.id&&a.condition==='BURN'&&a.status!=='RESOLVED'),'Payment burn alerts must resolve after the recovery streak');
 console.log('Payment traffic recovered and burn alerts resolved; historical budget consumption remains recorded.');
}
