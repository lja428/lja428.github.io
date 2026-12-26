# AI刷题机 v2.2.0

面向期末复习的单页刷题应用：内置《电机拖动及应用》400 题，同时支持导入 Word、Excel、CSV、TXT、JSON、PDF、题目截图/拍照（OCR）题库，安卓 App 还支持从微信/QQ 等分享直接导入；手机 Edge、电脑浏览器和安卓 App 均可使用。

## 在线使用

- GitHub Pages（长期免费）：https://lja428.github.io/
- CloudBase（体验版至 2027-06-18，仍为 v2.0）：https://motor400-quiz-helpless-minnow-d8fg1lrf38f622fb.webapps.tcloudbase.com

GitHub 仓库：https://github.com/lja428/lja428.github.io

## v2.2.0 新增功能

- 分享导入（安卓）：在微信、QQ、文件管理等 App 中选择“分享到 AI刷题机”或“打开方式 → AI刷题机”，即可把 Word / Excel / CSV / TXT / JSON / PDF / 图片直接送入导入预览，无需先保存再找文件选择器。支持多个常见 MIME 类型，单个分享文件上限 12MB；启动或后台运行时都会自动接收。
- 导入预览升级：解析后可直接编辑题干、选项、章节、答案和解析；题型切换自动保留/恢复选项；支持增删选项、批量修改全部题型或章节、按题干一键去重；缺少题干、选项或答案的题会标红定位，保存前默认章节为“未分类”，不再错误套用电机拖动章节。
- OCR 识别：支持选择题目截图/拍照，以及自动识别扫描版 PDF 并逐页渲染后 OCR（每次最多 10 页）。OCR 引擎 Tesseract.js 按需从 CDN 加载，首次使用需联网；若网络无法加载，仍可使用文本型 PDF、Word、Excel 或 TXT 导入。
- WebDAV 增量合并：
  - 上传前先读取云端备份并合并到本机，再加密写回，避免旧设备覆盖新题库或新记录；
  - “从 WebDAV 合并恢复”先展示云端摘要并确认，按题库和记录增量合并，不再整份覆盖；
  - 同一自建题库 ID 内容不同时，按 `updatedAt` 保留较新版本，旧版另存为“冲突副本”；记录按进度取较新、收藏取并集、笔记取较长、每日/考试/追问去重合并；
  - 显示上次同步时间、方向、设备与摘要；网络或密码错误时中止上传，不覆盖云端。
- 同步二维码模式：设置中可选择“仅刷题记录”或“全部（含自建题库）”；全部模式额外包含自建题库和 AI 追问，仍不包含 DeepSeek Key 与 AI 详解缓存；数据超过二维码容量时会明确提示改用 WebDAV 或加密备份。

## v2.1.0 新增功能

- 加密备份：设置“备份密码”后，可把全部数据压缩并用 PBKDF2-SHA256 + AES-GCM 加密导出为 `.aiquiz` 文件；恢复时自动识别明文或加密备份。
- WebDAV 同步：填写 WebDAV 地址、账号和密码，可把加密备份上传到坚果云、Nextcloud、OwnCloud 等兼容网盘，并在其他设备下载恢复；备份密码只保存在本机。
- 同步二维码：把进度、错题、收藏、笔记、每日统计和考试记录打包为 `AIQUIZ1:` 同步码并生成二维码，另一台设备可扫码或粘贴同步码合并数据；同步码不含 DeepSeek Key、题库和 AI 缓存，过大时会提示改用 WebDAV/加密备份。
- 动态智能复习：按掌握度动态延长间隔（10 分钟 → 1 小时 → 8 小时 → 1 天 → 3 天 → 7 天 → 15 天），连续答对 3 次以上间隔再乘 1.2，答错回到 10 分钟。
- 考前冲刺：按“错题 → 到期复习 → 薄弱章节未掌握题 → 其他未掌握题”自动组卷，最多 60 题。
- 学情报告：展示总正确率、已做题数、错题数、平均用时、章节 × 题型正确率热力图、薄弱章节推荐、最近 14 天刷题量柱状图，并可一键“冲刺本章”。
- 版本更新提示：应用会检查 `version.json`，发现新版本时在顶部显示更新条，点击即可清理旧缓存并刷新到新版；设置页增加“关于与更新”。
- 自动构建部署：GitHub Actions 在 `main` 分支源码变化时自动运行 `build_app.py`，把构建结果发布到 GitHub Pages。

## v2.0.0 主要功能

- 公式与图片：离线内嵌 KaTeX，题干、选项、解析、AI 回答和同类题中的 `$...$`、`$$...$$`、`\(...\)`、`\[...\]` 公式都会自动排版；导入 Word 时保留 OMML 公式和图片（图片自动压缩后存入本地题库）。
- 智能复习、每日目标、连续学习天数、章节掌握进度、每题本地笔记。
- 模拟考试：自定义抽题数量、倒计时或不限时、自动交卷、历史成绩与逐题解析。
- AI 能力：DeepSeek 详解、继续追问、AI 生成 3 道同类题、AI 学习诊断。
- 数据管理：全量备份导出/恢复、错题本导出 Word 和 CSV、多题库管理、导入预览校对。
- 体验优化：深色/浅色/跟随系统主题、左右滑动切题、真实进度与题量联动。

## 基础功能

- 题型：单选、多选、判断、填空、简答；判断题自动生成“对/错”选项。
- 练习模式：顺序、随机、错题重做、收藏、未做题目、智能复习、考前冲刺、模拟考试、学情报告。
- 答题反馈：提交后即时判分，展示你的答案、正确答案、原解析；简答题可自评答对/半对/答错。
- 题库管理：导入后预览校对题型、答案、解析，可删除题目；支持多个本地题库切换和删除。
- 收藏标记、答题卡、错题 CSV 导出、当前题库 JSON 导出、答题计时。
- DeepSeek 详解：单题按需生成、提交后自动生成、批量补全并支持停止；结果只缓存到当前浏览器或 App 本地。
- 本地保存：进度、错题、收藏、笔记、追问、考试成绩和 AI 详解按题库隔离存储，刷新不丢失。

## 本地运行

```bash
python3 build_app.py
python3 -m http.server 8000
```

浏览器打开 `http://127.0.0.1:8000/`。直接双击 `index.html` 也可以使用；DeepSeek 请求由浏览器直接发往官方接口。

## DeepSeek 配置

1. 点击右上角“设置”。
2. 填入 DeepSeek API Key（`sk-...`），模型默认 `deepseek-chat`。
3. 点击“测试连接”，成功后保存。
4. 可开启“提交答案后自动生成 DeepSeek 详细解析”，也可以在单题页面手动生成、继续追问、生成同类题，或在首页进入“AI 学习诊断”。

说明：Key 只保存在当前浏览器/App 的 `localStorage`，不会写入 HTML 或上传到刷题机服务器；明文备份、加密备份和二维码同步码都不包含 Key。换设备后需要重新填写或通过 WebDAV 以外的方式自行配置。

## 云同步与备份说明

- 明文全量备份：设置 → 数据管理 → 导出全量备份，适合本机留档。
- 加密备份：设置 → 云同步与加密备份 → 填写备份密码 → 导出加密备份（`.aiquiz`）。
- WebDAV：填写 WebDAV 地址（如坚果云 `https://dav.jianguoyun.com/dav/`）、账号和密码，应用会在地址后追加 `aiquiz-backup.json` 并使用备份密码加密上传。安卓 App 通过原生网络桥发起请求；网页版会受浏览器 CORS 限制，建议用安卓 App 或加密备份文件。
- WebDAV 合并：上传时会先 GET 云端备份并合并（云端不存在/404 时直接上传），再 PUT 合并后的加密备份；恢复时合并而非覆盖，并在确认框中显示云端题库数量、已答题数和更新时间。题库冲突会生成“原题库名（冲突副本）”，不会丢失旧版本；本机设置、DeepSeek Key、WebDAV 配置和备份密码保留本机。
- 同步二维码：设置 → 生成同步二维码，可选择“仅刷题记录”或“全部（含自建题库）”；另一台设备用“扫码 / 粘贴同步码”导入。浏览器支持 `BarcodeDetector` 时可直接调用摄像头扫码，不支持时会提示粘贴同步码。
- 同步合并规则：进度取更新时间较新的一方，收藏取并集，笔记取较长文本，每日统计取较大值，考试记录与 AI 追问去重合并，AI 详解缓存取较长内容；自建题库按 `updatedAt` 取新并把旧版存为冲突副本。

## 题库文件格式

### JSON

```json
[
  {
    "type": "single",
    "stem": "题干……",
    "options": [
      {"key": "A", "text": "选项 A"},
      {"key": "B", "text": "选项 B"}
    ],
    "answer": "B",
    "explanation": "原解析……"
  }
]
```

### Excel / CSV

表头可使用：`题干, 选项, 答案, 解析`，题型可填 `single / multiple / judge / fill / short` 或 `单选 / 多选 / 判断 / 填空 / 简答`。

### TXT / Word

按题号、选项、答案、解析分段排版：

```text
1. 题干……
A. 选项 A
B. 选项 B
答案：B
解析：……
```

Word 中的公式（OMML）会转换为 LaTeX 并使用 KaTeX 渲染；插入的图片会压缩为 JPEG 后随题目显示。扫描版 PDF 和题目截图会通过 OCR 识别（首次需联网加载 Tesseract.js，扫描版 PDF 单次最多 10 页），识别后请在预览中校对题干、选项和答案。

## 文件说明

- `index.html`：最终应用，已内置 400 题、JSZip、qrcode-generator 与离线 KaTeX，可直接打开或部署。
- `questions.json`：内置结构化题库。
- `app.full.template.html`：完整版前端模板。
- `build_app.py`：把题库、JSZip、qrcode-generator 与 KaTeX 注入模板，生成 `index.html`。
- `version.json`：当前版本与更新说明，供应用内更新提示读取。
- `vendor/jszip.min.js`：浏览器内解析 DOCX/XLSX 的本地依赖。
- `vendor/qrcode.min.js`：生成同步二维码的本地依赖。
- `vendor/katex/`：离线 KaTeX 0.16.11 及内嵌字体的 CSS。
- `manifest.webmanifest`、`sw.js`、`assets/`：PWA 配置、离线缓存和图标。
- `.github/workflows/build-and-deploy.yml`：GitHub Actions 自动构建并发布 GitHub Pages。
- `android-app/`：安卓 WebView 工程与打包产物。

## 自动构建部署

仓库 `main` 分支包含完整源码；每次推送后，GitHub Actions 会：

1. 安装 Python 3；
2. 执行 `python3 build_app.py` 生成 `index.html`；
3. 把 `index.html`、`manifest.webmanifest`、`sw.js`、`version.json`、`assets/` 复制到 `site/`；
4. 使用 `actions/deploy-pages@v4` 发布到 GitHub Pages。

发布新版本时，只需修改 `version.json` 的 `version`、`app.full.template.html` 中的 `APP_VERSION`，提交推送即可。

## 安卓 App

`AI刷题机-v2.2.0.apk` 为离线 WebView 包；题库和页面资源（含 KaTeX、qrcode-generator）已打包在 App 内，DeepSeek 请求通过原生网络桥直连官方接口，WebDAV 请求通过 `AndroidHttp.request` 原生网络桥发送，不受 WebView CORS 限制。安卓端已补齐：
- 文件选择器：内置“导入题库”可直接选择手机里的 Word/Excel/PDF/图片等文件；
- 分享导入：支持从微信、QQ、文件管理等通过“分享到 AI刷题机”或“打开方式”接收文件，经 `AndroidImport.getPendingFile()` 传入网页层并自动进入导入预览；
- 下载桥：导出备份、CSV、Word 错题本会保存到手机“下载”目录；
- Android 8/9 首次导出会申请存储权限，Android 10+ 使用 MediaStore 无需存储权限。