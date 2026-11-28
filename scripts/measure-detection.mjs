// Run with local traffic active. Temporarily delays the selected bundled service.
import fs from 'node:fs';
import assert from 'node:assert/strict';
import {setTimeout as delay} from 'node:timers/promises';
const env=Object.fromEntries(fs.readFileSync('.env','utf8').trim().split('\n').map(line=>{const i=line.indexOf('=');return [line.slice(0,i),line.slice(i+1)];}));
const origin=process.env.PLATFORM_URL||'http://127.0.0.1:5173';
let token;
async function api(path,method='GET',body){
 const response=await fetch(origin+'/api'+path,{method,headers:{...(token?{Authorization:'Bearer '+token}:{}),...(body?{'Content-Type':'application/json'}:{})},body:body?JSON.stringify(body):undefined,signal:AbortSignal.timeout(15000)});
 assert.ok(response.ok,`${path}: HTTP ${response.status}`);return response.json();
}
token=(await api('/auth/login','POST',{email:env.BOOTSTRAP_EMAIL,password:env.BOOTSTRAP_PASSWORD})).accessToken;
const serviceName=process.env.MEASUREMENT_SERVICE||'user-service';
assert.ok(['user-service','order-service','payment-service'].includes(serviceName),'Only bundled local services may be measured.');
const payment=(await api('/services')).find(s=>s.metricName===serviceName);
assert.ok(payment?.telemetry?.quality==='VALID'&&payment.telemetry.requests>0,'Start traffic and wait for valid telemetry first.');
const history=await api(`/telemetry/${payment.id}/history?hours=1`);
const preceding=history.filter(m=>m.quality==='VALID'&&m.p95!=null&&m.time<payment.telemetry.time);
assert.ok(preceding.length>=5,'At least five preceding valid minute samples are required. Run healthy traffic for six minutes first.');
const baselineAlerts=await api('/alerts');
assert.ok(!baselineAlerts.some(a=>a.serviceId===payment.id&&a.condition==='LATENCY_ANOMALY'&&a.status!=='RESOLVED'),'Wait for the previous latency anomaly to recover first.');
const started=Date.now();
try {
 await api(`/demo/services/${payment.id}/fault`,'POST',{mode:'database'});
 console.log('Measuring local database-delay detection; normal operation will be restored.');
 while(Date.now()-started<240000){
  await delay(5000);
  const current=(await api('/services')).find(s=>s.id===payment.id);
  const alert=(await api('/alerts')).find(a=>a.serviceId===payment.id&&a.condition==='LATENCY_ANOMALY'&&Date.parse(a.createdAt)>=started);
  if(!alert)continue;
  const advice=await api(`/recommendations/${payment.id}`);
  assert.ok(advice.some(r=>r.possibleCause==='Database performance degradation'),'New condition must retain database evidence.');
  const report={measuredAt:new Date().toISOString(),scenario:'Local simulated database delay',service:serviceName,samples:1,pollIntervalSeconds:5,faultStartedAt:new Date(started).toISOString(),alertCreatedAt:alert.createdAt,alertCreationDelaySeconds:(Date.parse(alert.createdAt)-started)/1000,clientObservationDelaySeconds:(Date.now()-started)/1000,baseline:{p95:payment.telemetry.p95,requests:payment.telemetry.requests},detected:{p95:current.telemetry.p95,databaseLatency:current.telemetry.databaseLatency,availability:current.evaluation.availability,burnRate:current.evaluation.burnRate,quality:current.telemetry.quality},recommendationVerified:true,limitations:'Single local functional measurement, not a benchmark. Database delay is simulated. This measures latency anomaly detection independently of SLO target calibration. No isolated processing latency or instrumentation overhead measurement.'};
  fs.mkdirSync('docs/results',{recursive:true});fs.writeFileSync('docs/results/detection.json',JSON.stringify(report,null,2)+'\n');console.log(JSON.stringify(report,null,2));process.exitCode=0;break;
 }
 assert.ok(fs.existsSync('docs/results/detection.json')&&Date.parse(JSON.parse(fs.readFileSync('docs/results/detection.json')).faultStartedAt)===started,'No new latency anomaly within four minutes.');
}finally{await api(`/demo/services/${payment.id}/fault`,'POST',{mode:'normal'});console.log('Normal operation restored.');}
