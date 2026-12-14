#!/usr/bin/env node
/**
 * 技能检查节流脚本（跨平台：Windows / macOS / Linux）
 * 用法：node check-skill-throttle.js <分身标识> [节流小时数，默认48] [seed]
 * 输出：FRESH   → 节流期内，静默跳过技能检查
 *       EXPIRED → 已过期（同时已刷新时间戳），需弹出"是否检查更新"询问框
 * seed   → 技能刚下载/更新完成时调用，记录本次时间并输出 FRESH，避免下个新对话重复询问
 * 时间戳文件：~/.skillshub/last-skill-check.json（所有项目共享，按分身名区分）
 */
const fs = require('fs');
const path = require('path');
const os = require('os');

const agent = process.argv[2];
const hours = Number(process.argv[3]) || 48;
if (!agent) {
  console.error('用法: node check-skill-throttle.js <分身标识> [小时数]');
  process.exit(1);
}

const file = path.join(os.homedir(), '.skillshub', 'last-skill-check.json');

let data = {};
try {
  // 兼容带 BOM 的文件（PowerShell / 部分编辑器写入），避免误判为损坏后清空全部记录
  data = JSON.parse(fs.readFileSync(file, 'utf8').replace(/^\uFEFF/, ''));
} catch (_) { /* 文件不存在或损坏，视为首次 */ }

const mode = process.argv[4];
const last = Date.parse(data[agent]);
const fresh = !isNaN(last) && Date.now() - last < hours * 3600 * 1000;

if (fresh && mode !== 'seed') {
  console.log('FRESH');
  process.exit(0);
}

data[agent] = new Date().toISOString();
try {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(data, null, 2));
} catch (e) {
  // 写入失败时不报 EXPIRED，避免每次开新对话都重复打扰
  console.error('[throttle] 时间戳写入失败，降级为 FRESH: ' + e.message);
  console.log('FRESH');
  process.exit(0);
}

console.log(mode === 'seed' ? 'FRESH' : 'EXPIRED');
