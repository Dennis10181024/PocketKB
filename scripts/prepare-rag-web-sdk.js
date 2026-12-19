'use strict';

const fs = require('node:fs');
const path = require('node:path');
const { spawnSync } = require('node:child_process');

const output = path.resolve(__dirname, '../web-pwa/vendor/rag-sdk');
const staging = path.resolve(__dirname, '../android/.tooling/rag-web-npm');
const modules = path.join(staging, 'node_modules');
const dependencies = ['@litert-lm/core@0.20.1', '@litertjs/utils@2.6.0'];
fs.mkdirSync(staging, { recursive: true });
const npm = spawnSync(process.platform === 'win32' ? 'npm.cmd' : 'npm',
  ['install', '--prefix', '.', '--no-audit', '--no-fund', '--ignore-scripts', '--save-exact', ...dependencies],
  { cwd: staging, stdio: 'inherit', shell: process.platform === 'win32' });
if (npm.status !== 0) throw npm.error || new Error('無法安裝 LiteRT-LM Web SDK');

const files = [];
function publish(from, to, localize = false) {
  for (const entry of fs.readdirSync(from, { withFileTypes: true })) {
    const source = path.join(from, entry.name);
    const relative = path.posix.join(to, entry.name);
    if (entry.isDirectory()) {
      if (entry.name !== 'testing') publish(source, relative, localize);
      continue;
    }
    if (!/\.(js|wasm)$/.test(entry.name)) continue;
    const target = path.join(output, relative);
    fs.mkdirSync(path.dirname(target), { recursive: true });
    if (localize && entry.name.endsWith('.js')) {
      const link = path.posix.relative(path.posix.dirname(relative), 'utils/index.js');
      fs.writeFileSync(target, fs.readFileSync(source, 'utf8').replaceAll("'@litertjs/utils'", JSON.stringify(link)));
    } else fs.copyFileSync(source, target);
    files.push(relative);
  }
}
publish(path.join(modules, '@litert-lm/core/dist'), 'core/dist', true);
publish(path.join(modules, '@litert-lm/core/wasm'), 'core/wasm');
publish(path.join(modules, '@litertjs/utils/dist'), 'utils');
fs.writeFileSync(path.join(output, 'manifest.json'), JSON.stringify({ version: '0.20.1', files: files.sort() }) + '\n');
console.log('已準備 LiteRT-LM Web SDK 0.20.1。模型另由瀏覽器確認後下載。');
