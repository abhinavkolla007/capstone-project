import fs from 'node:fs';
import crypto from 'node:crypto';
const random = () => crypto.randomBytes(24).toString('hex');
const keys = ['DB_PASSWORD', 'JWT_SECRET', 'BOOTSTRAP_EMAIL', 'BOOTSTRAP_PASSWORD', 'DEMO_TOKEN', 'GRAFANA_PASSWORD'];
let values;
if (fs.existsSync('.env')) {
  values = Object.fromEntries(fs.readFileSync('.env', 'utf8').split('\n')
    .filter(line => line.trim() && !line.trim().startsWith('#') && line.includes('='))
    .map(line => {
      const at = line.indexOf('=');
      let value = line.slice(at + 1).trim();
      if ((value.startsWith('"') && value.endsWith('"')) || (value.startsWith("'") && value.endsWith("'"))) value = value.slice(1, -1);
      return [line.slice(0, at).trim(), value];
    }));
  const missing = keys.filter(key => !values[key]);
  if (missing.length || Buffer.byteLength(values.JWT_SECRET || '') < 32 || (values.BOOTSTRAP_PASSWORD || '').length < 12 || Buffer.byteLength(values.BOOTSTRAP_PASSWORD || '') > 72) {
    console.error('Existing .env is incomplete or has invalid secret lengths. Fill in the required values before starting. Existing credentials were not changed.');
    process.exit(1);
  }
  console.log('Existing .env preserved.');
} else {
  values = {DB_PASSWORD:random(), JWT_SECRET:random(), BOOTSTRAP_EMAIL:'admin@reliability.local', BOOTSTRAP_PASSWORD:random(), DEMO_TOKEN:random(), GRAFANA_PASSWORD:random()};
  fs.writeFileSync('.env', Object.entries(values).map(([key,value]) => key+'='+value).join('\n')+'\n', {mode:0o600,flag:'wx'});
  console.log('Generated local-only secrets.');
}
fs.mkdirSync('.local', {recursive:true});
if (!fs.existsSync('.local/access.txt')) {
  fs.writeFileSync('.local/access.txt', 'Admin console: http://localhost:5173/signin/admin\nEmail: '+values.BOOTSTRAP_EMAIL+'\nPassword: '+values.BOOTSTRAP_PASSWORD+'\n\nGrafana: http://localhost:3001\nUsername: admin\nPassword: '+values.GRAFANA_PASSWORD+'\n', {mode:0o600,flag:'wx'});
}
console.log('Login details: .local/access.txt');
