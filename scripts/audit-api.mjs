// Mutating integration checks for the disposable audit Compose project only.
import fs from 'node:fs';
import crypto from 'node:crypto';
import assert from 'node:assert/strict';
const origin = 'http://127.0.0.1:15173';
const env = Object.fromEntries(fs.readFileSync('.env', 'utf8').split('\n').filter(line => line.includes('=')).map(line => { const at = line.indexOf('='); return [line.slice(0, at), line.slice(at + 1)]; }));
let checks = 0;
async function request(path, {method='GET', body, token, status=200} = {}) {
  const response = await fetch(origin + '/api' + path, {
    method, signal: AbortSignal.timeout(15000),
    headers: {...(token ? {Authorization: 'Bearer ' + token} : {}), ...(body !== undefined ? {'Content-Type':'application/json'} : {})},
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  assert.equal(response.status, status, `${method} ${path}`);
  checks++;
  const text = await response.text();
  return text ? JSON.parse(text) : null;
}
const login = (email,password,consoleRole,status=200) => request('/auth/login',{method:'POST',body:{email,password,consoleRole},status});
await request('/services',{status:401});
const admin = await login(env.BOOTSTRAP_EMAIL, env.BOOTSTRAP_PASSWORD, 'ADMIN');
const token = admin.accessToken;
const suffix = crypto.randomBytes(5).toString('hex');
const password = crypto.randomBytes(20).toString('hex');
const devEmail = `audit-dev-${suffix}@example.com`, sreEmail = `audit-sre-${suffix}@example.com`;
const dev = await request('/auth/register',{method:'POST',body:{email:devEmail,password,role:'ADMIN'},status:201});
assert.equal(dev.role,'DEVELOPER');
await request('/auth/register',{method:'POST',body:{email:devEmail,password},status:409});
await login(devEmail,'wrong-password','DEVELOPER',401);
await login(devEmail,password,'ADMIN',403);
const devToken = (await login(devEmail,password,'DEVELOPER')).accessToken;
assert.deepEqual(await request('/services',{token:devToken}),[]);
await request('/users',{token:devToken,status:403});
const sre = await request('/auth/register',{method:'POST',body:{email:sreEmail,password},status:201});
await request(`/users/${sre.id}/role`,{method:'PUT',token,body:{role:'SRE'}});
const sreToken = (await login(sreEmail,password,'SRE')).accessToken;
await request(`/users/${sre.id}/role`,{method:'PUT',token,body:{},status:400});
await request(`/users/${admin.user.id}/role`,{method:'PUT',token,body:{role:'DEVELOPER'},status:409});
const services = await request('/services',{token});
const review = services.find(s=>s.metricName==='review-payment');
assert.ok(review);
const input = {name:'Audit service',metricName:'audit-'+suffix,environment:'test',description:'Disposable integration fixture'};
const service = await request('/services',{method:'POST',token,body:input,status:201});
await request('/services',{method:'POST',token,body:input,status:409});
await request('/services',{method:'POST',token:sreToken,body:{...input,metricName:'sre-'+suffix},status:403});
await request(`/services/${service.id}`,{method:'PUT',token,body:{...input,name:'Updated audit service',enabled:false}});
assert.equal((await request(`/services/${service.id}`,{token})).enabled,false);
await request(`/services/${review.id}/assignments/${dev.id}`,{method:'PUT',token});
assert.deepEqual(await request(`/users/${dev.id}/assignments`,{token}),[review.id]);
assert.equal((await request('/services',{token:devToken})).length,1);
await request(`/services/${service.id}`,{token:devToken,status:404});
await request(`/services/${review.id}`,{method:'PUT',token:devToken,body:{...input,enabled:true},status:403});
const policy = await request(`/services/${review.id}/policy`,{token});
await request(`/services/${review.id}/policy`,{method:'PUT',token,body:{...policy,criticalBurn:1},status:400});
await request(`/services/${review.id}/policy`,{method:'PUT',token,body:{...policy,recoveryStreak:2}});
assert.equal((await request(`/services/${review.id}/policy`,{token})).recoveryStreak,2);
for (const kind of ['AVAILABILITY','LATENCY']) {
  const proposal = await request(`/slo/generate/${review.id}`,{method:'POST',token:sreToken,body:{historyDays:7,kind},status:201});
  assert.equal(proposal.kind,kind);
  await request(`/slo/${review.id}/${proposal.id}/approve`,{method:'PUT',token:sreToken});
  await request(`/slo/${review.id}/${proposal.id}/approve`,{method:'PUT',token:sreToken,status:409});
}
await request(`/slo/generate/${review.id}`,{method:'POST',token:devToken,body:{historyDays:7,kind:'AVAILABILITY'},status:403});
assert.equal((await request(`/error-budget/${review.id}`,{token:devToken})).length,2);
assert.ok((await request(`/telemetry/${review.id}/history?hours=24`,{token:devToken})).length > 0);
await request(`/telemetry/${review.id}/history?hours=0`,{token,status:400});
await request(`/demo/services/${review.id}/fault`,{method:'POST',token,body:{},status:400});
const alerts = await request('/alerts',{token});
const alert = alerts.find(a=>a.serviceId===review.id && a.status!=='RESOLVED');
assert.ok(alert,'Seeded review incident must exist');
await request(`/alerts/${alert.id}/acknowledge`,{method:'PUT',token:devToken,status:403});
await request(`/alerts/${alert.id}/acknowledge`,{method:'PUT',token:sreToken});
assert.equal((await request(`/alerts/${alert.id}`,{token})).status,'ACKNOWLEDGED');
await request(`/incidents/${alert.incidentId}`,{token:devToken});
const advice = await request(`/recommendations/${review.id}`,{token:devToken});
assert.ok(advice.length);
await request(`/recommendations/${advice[0].id}/review`,{method:'PUT',token:sreToken,body:{},status:400});
await request(`/recommendations/${advice[0].id}/review`,{method:'PUT',token:sreToken,body:{status:'ACCEPTED'}});
assert.equal((await request(`/recommendations/${review.id}`,{token}))[0].status,'ACCEPTED');
await request(`/services/${review.id}/assignments/${dev.id}`,{method:'DELETE',token});
await request(`/services/${review.id}`,{token:devToken,status:404});
await request(`/services/${review.id}/assignments/${dev.id}`,{method:'PUT',token});
// Keep only this disposable environment's login fixtures for manual browser checks.
fs.mkdirSync('.local',{recursive:true});
fs.writeFileSync('.local/audit-accounts.json',JSON.stringify({developer:{email:devEmail,password},sre:{email:sreEmail,password},serviceId:review.id}),{mode:0o600});
console.log(`PASS: ${checks} API requests checked, including all roles, CRUD, policies, SLO approval, budgets, incidents, reviews, and assignment revocation.`);
