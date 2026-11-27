/**
 * 零依赖一键上传 瑞通知 (RuiNotify) 到 GitHub、触发 Actions 编译并发布 Release APK
 *
 * 用法 (PowerShell):
 *   $env:GITHUB_TOKEN="ghp_你的GitHubToken"
 *   node scripts/upload-to-github.js ruitongzhi
 */

import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT_DIR = path.resolve(__dirname, '..');

const TOKEN = (process.env.GITHUB_TOKEN || '').trim();
const REPO_NAME = (process.argv[2] || 'hookbell').trim();
const RELEASE_TAG = (process.env.RELEASE_TAG || 'v2.5.1').trim();
const RELEASE_TITLE = (process.env.RELEASE_TITLE || `瑞通知 ${RELEASE_TAG}`).trim();
const RELEASE_NOTES = (process.env.RELEASE_NOTES || '').trim();
const COMMIT_MSG = (process.env.COMMIT_MSG || `release(${RELEASE_TAG}): update 瑞通知`).trim();
const IS_PRIVATE = process.env.GITHUB_PUBLIC === 'true' ? false : (process.env.GITHUB_PRIVATE === 'true');

if (!TOKEN) {
  console.error('❌ 缺少环境变量 GITHUB_TOKEN。');
  console.error('请先在 GitHub 生成 Personal Access Token (Classic，勾选 repo 和 workflow 权限)：');
  console.error('  https://github.com/settings/tokens/new?scopes=repo,workflow&description=RuiNotify-Release');
  console.error('\n然后在 PowerShell 运行：');
  console.error('  $env:GITHUB_TOKEN="ghp_你的Token"');
  console.error(`  node scripts/upload-to-github.js ${REPO_NAME}`);
  process.exit(1);
}

const IGNORE_DIRS = new Set(['.git', '.tools', '.signing', '.kotlin', 'node_modules', 'data', '.gradle', '.idea', 'build', 'dist']);
const IGNORE_FILES = new Set(['.admin_token', 'local.properties', 'LOCAL_NOTES.md', 'services.json', 'keystore.properties', 'Thumbs.db', '.DS_Store']);

function collectFiles(dir, relPrefix = '') {
  const results = [];
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    if (entry.isDirectory()) {
      if (IGNORE_DIRS.has(entry.name)) continue;
      results.push(...collectFiles(path.join(dir, entry.name), relPrefix ? `${relPrefix}/${entry.name}` : entry.name));
    } else if (entry.isFile()) {
      if (IGNORE_FILES.has(entry.name) || entry.name.endsWith('.db') || entry.name.endsWith('.apk') || entry.name.endsWith('.tar.gz') || entry.name.endsWith('.jks') || entry.name.endsWith('.keystore')) continue;
      const fullPath = path.join(dir, entry.name);
      const repoPath = relPrefix ? `${relPrefix}/${entry.name}` : entry.name;
      results.push({ fullPath, repoPath });
    }
  }
  return results;
}

async function ghApi(endpoint, options = {}) {
  const res = await fetch(`https://api.github.com${endpoint}`, {
    ...options,
    headers: {
      Authorization: `Bearer ${TOKEN}`,
      Accept: 'application/vnd.github+json',
      'X-GitHub-Api-Version': '2022-11-28',
      'User-Agent': 'RuiNotify-Uploader',
      'Content-Type': 'application/json',
      ...(options.headers || {})
    }
  });
  const text = await res.text();
  let json = {};
  try { json = text ? JSON.parse(text) : {}; } catch {}
  return { ok: res.ok, status: res.status, data: json, raw: text };
}

async function sleep(ms) {
  return new Promise((r) => setTimeout(r, ms));
}

async function uploadReleaseApk(owner, repo, tag, apkPath) {
  if (!fs.existsSync(apkPath)) {
    console.log(`⚠️ 未找到本地 APK (${apkPath})，跳过 Release 附件上传。`);
    return null;
  }
  const apkName = path.basename(apkPath);
  const apkBuf = fs.readFileSync(apkPath);

  console.log(`6/6 发布 GitHub Release (${tag}) 并上传 ${apkName}...`);
  let relRes = await ghApi(`/repos/${owner}/${repo}/releases/tags/${encodeURIComponent(tag)}`);
  let release = relRes.ok ? relRes.data : null;

  if (!release) {
    const createRel = await ghApi(`/repos/${owner}/${repo}/releases`, {
      method: 'POST',
      body: JSON.stringify({
        tag_name: tag,
        name: RELEASE_TITLE,
        body: RELEASE_NOTES || [
          '## 🎉 更新内容',
          '- **新增原生 iOS 风格「监控」页面**：直连 Komari 服务监控，实时展示节点在线状态、CPU / 内存 / 硬盘占用、负载及上下行网速',
          '- **新增原生 iOS 文件风格「网盘」页面**：直连 OpenList，支持目录浏览、新建文件夹、调用系统播放器播放视频/音频及一键复制直链与 WebDAV 路径',
          '- **自动同步服务配置**：服务端新增 `/api/app/services` 接口，连接中继服务器后自动下发监控与网盘地址，也可在设置页自定义',
          '',
          `> 直接下载下方 \`${apkName}\` 安装到 Android 手机即可覆盖升级（保留原有配置）。`
        ].join('\n'),
        draft: false,
        prerelease: false
      })
    });
    if (!createRel.ok) {
      throw new Error(`创建 Release 失败 (${createRel.status}): ${createRel.data.message || createRel.raw}`);
    }
    release = createRel.data;
  }

  // Delete existing asset with same name if re-uploading
  if (Array.isArray(release.assets)) {
    for (const asset of release.assets) {
      if (asset.name === apkName) {
        await ghApi(`/repos/${owner}/${repo}/releases/assets/${asset.id}`, { method: 'DELETE' });
      }
    }
  }

  const uploadUrl = `https://uploads.github.com/repos/${owner}/${repo}/releases/${release.id}/assets?name=${encodeURIComponent(apkName)}`;
  const upRes = await fetch(uploadUrl, {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${TOKEN}`,
      Accept: 'application/vnd.github+json',
      'X-GitHub-Api-Version': '2022-11-28',
      'User-Agent': 'RuiNotify-Uploader',
      'Content-Type': 'application/vnd.android.package-archive',
      'Content-Length': String(apkBuf.length)
    },
    body: apkBuf
  });
  const upText = await upRes.text();
  if (!upRes.ok) {
    throw new Error(`上传 APK 附件失败 (${upRes.status}): ${upText}`);
  }
  const assetData = JSON.parse(upText);
  return { releaseUrl: release.html_url, downloadUrl: assetData.browser_download_url };
}

async function main() {
  console.log('1/6 验证 GitHub Token...');
  const me = await ghApi('/user');
  if (!me.ok) {
    throw new Error(`Token 验证失败 (${me.status}): ${me.data.message || me.raw}`);
  }
  const owner = me.data.login;
  console.log(`    ✅ 已登录账号: ${owner}`);

  console.log(`2/6 检查或创建仓库 ${owner}/${REPO_NAME} (${IS_PRIVATE ? '私有' : '公开'})...`);
  let repoRes = await ghApi(`/repos/${owner}/${REPO_NAME}`);
  let defaultBranch = 'main';
  if (repoRes.status === 404) {
    const createRes = await ghApi('/user/repos', {
      method: 'POST',
      body: JSON.stringify({
        name: REPO_NAME,
        private: IS_PRIVATE,
        auto_init: true,
        description: '瑞通知 (RuiNotify) - iOS 扁平化风格 Android Webhook 实时推送应用与自托管中继后端'
      })
    });
    if (!createRes.ok) {
      throw new Error(`创建仓库失败 (${createRes.status}): ${createRes.data.message || createRes.raw}`);
    }
    defaultBranch = createRes.data.default_branch || 'main';
    console.log(`    ✅ 仓库已创建，等待初始化分支 ${defaultBranch}...`);
    await sleep(2000);
  } else if (repoRes.ok) {
    defaultBranch = repoRes.data.default_branch || 'main';
    console.log(`    ✅ 仓库已存在，目标分支: ${defaultBranch}`);
    await ghApi(`/repos/${owner}/${REPO_NAME}`, {
      method: 'PATCH',
      body: JSON.stringify({
        description: '瑞通知 (RuiNotify) - iOS 扁平化风格 Android Webhook 实时推送应用与自托管中继后端'
      })
    });
  } else {
    throw new Error(`查询仓库失败 (${repoRes.status}): ${repoRes.data.message || repoRes.raw}`);
  }

  console.log(`3/6 读取分支 ${defaultBranch} 最新提交...`);
  let refRes = await ghApi(`/repos/${owner}/${REPO_NAME}/git/ref/heads/${defaultBranch}`);
  if (!refRes.ok) {
    await sleep(2000);
    refRes = await ghApi(`/repos/${owner}/${REPO_NAME}/git/ref/heads/${defaultBranch}`);
  }
  if (!refRes.ok) {
    throw new Error(`无法读取分支引用 (${refRes.status})。若仓库是完全空仓库，请先在网页上初始化一个 README 后重试。`);
  }
  const parentCommitSha = refRes.data.object.sha;

  const files = collectFiles(ROOT_DIR);
  console.log(`4/6 打包上传 ${files.length} 个项目文件（已自动排除敏感配置与构建缓存）...`);

  const treeItems = [];
  for (const f of files) {
    const buf = fs.readFileSync(f.fullPath);
    const isBinary = buf.includes(0);
    if (isBinary) {
      const blobRes = await ghApi(`/repos/${owner}/${REPO_NAME}/git/blobs`, {
        method: 'POST',
        body: JSON.stringify({ content: buf.toString('base64'), encoding: 'base64' })
      });
      if (!blobRes.ok) {
        throw new Error(`上传二进制文件失败 ${f.repoPath}: ${blobRes.data.message || blobRes.raw}`);
      }
      treeItems.push({ path: f.repoPath, mode: '100644', type: 'blob', sha: blobRes.data.sha });
    } else {
      treeItems.push({ path: f.repoPath, mode: '100644', type: 'blob', content: buf.toString('utf8') });
    }
  }

  const treeRes = await ghApi(`/repos/${owner}/${REPO_NAME}/git/trees`, {
    method: 'POST',
    body: JSON.stringify({ tree: treeItems })
  });
  if (!treeRes.ok) {
    throw new Error(`上传文件树失败 (${treeRes.status}): ${treeRes.data.message || treeRes.raw}`);
  }

  const commitRes = await ghApi(`/repos/${owner}/${REPO_NAME}/git/commits`, {
    method: 'POST',
    body: JSON.stringify({
      message: COMMIT_MSG,
      tree: treeRes.data.sha,
      parents: [parentCommitSha]
    })
  });
  if (!commitRes.ok) {
    throw new Error(`创建提交失败 (${commitRes.status}): ${commitRes.data.message || commitRes.raw}`);
  }

  console.log('5/6 推送更新到远端分支...');
  const updateRes = await ghApi(`/repos/${owner}/${REPO_NAME}/git/refs/heads/${defaultBranch}`, {
    method: 'PATCH',
    body: JSON.stringify({ sha: commitRes.data.sha })
  });
  if (!updateRes.ok) {
    throw new Error(`推送分支失败 (${updateRes.status}): ${updateRes.data.message || updateRes.raw}\n提示: 请确认 Token 已勾选 "workflow" 权限！`);
  }

  const apkPath = path.join(ROOT_DIR, 'dist', `RuiNotify-${RELEASE_TAG}.apk`);
  const relInfo = await uploadReleaseApk(owner, REPO_NAME, RELEASE_TAG, apkPath);

  console.log('\n====================================================');
  console.log('🎉 瑞通知 已成功更新并上架 GitHub！');
  console.log(`📦 仓库地址:   https://github.com/${owner}/${REPO_NAME}`);
  console.log(`🔨 构建进度:   https://github.com/${owner}/${REPO_NAME}/actions`);
  if (relInfo) {
    console.log(`🏷️ Release页:  ${relInfo.releaseUrl}`);
    console.log(`⬇️ APK直链:   ${relInfo.downloadUrl}`);
  }
  console.log('====================================================');
}

main().catch((err) => {
  console.error('\n❌ 上传失败:', err.message);
  process.exit(1);
});
