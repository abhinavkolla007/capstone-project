import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import {spawnSync} from 'node:child_process';
import {fileURLToPath} from 'node:url';
const script = fileURLToPath(new URL('./init-local.mjs',import.meta.url));
function fixture(t) { const root = fs.mkdtempSync(path.join(os.tmpdir(),'reliability-init-')); t.after(()=>fs.rmSync(root,{recursive:true,force:true})); return root; }
const run = cwd => spawnSync(process.execPath,[script],{cwd,encoding:'utf8'});
test('fresh credentials are private, stable, and recover a missing access note', t=>{
  const root=fixture(t);
  assert.equal(run(root).status,0);
  const env=fs.readFileSync(path.join(root,'.env'),'utf8');
  const note=fs.readFileSync(path.join(root,'.local/access.txt'),'utf8');
  assert.equal(run(root).status,0);
  assert.equal(fs.readFileSync(path.join(root,'.env'),'utf8'),env);
  fs.unlinkSync(path.join(root,'.local/access.txt'));
  assert.equal(run(root).status,0);
  assert.equal(fs.readFileSync(path.join(root,'.local/access.txt'),'utf8'),note);
  assert.equal(fs.statSync(path.join(root,'.env')).mode & 0o777,0o600);
});
test('incomplete configuration fails without replacing existing credentials',t=>{
  const root=fixture(t);
  fs.writeFileSync(path.join(root,'.env'),'DB_PASSWORD=keep-existing\n');
  assert.equal(run(root).status,1);
  assert.equal(fs.readFileSync(path.join(root,'.env'),'utf8'),'DB_PASSWORD=keep-existing\n');
  assert.equal(fs.existsSync(path.join(root,'.local/access.txt')),false);
});
