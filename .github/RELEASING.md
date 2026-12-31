# 发布指南 / Release guide

## 首次配置 / Setup

将 `.github` 合入默认分支。发布所选提交也必须包含工作流和脚本。仅发布可信提交，发布任务会使用平台凭据。

Merge `.github` into the default branch. The release commit must also include the workflow and scripts. Only release trusted commits because publishing jobs use platform credentials.

在 **Settings → Secrets and variables → Actions** 中配置以下四项。GitHub 令牌由 Actions 自动提供。

Configure these four entries under **Settings → Secrets and variables → Actions**. Actions supplies the GitHub token.

| 类型 / Type | 名称 / Name | 用途 / Purpose |
| --- | --- | --- |
| Variables | `MODRINTH_PROJECT_ID` | Modrinth 项目 ID / Modrinth project ID |
| Variables | `CURSEFORGE_PROJECT_ID` | CurseForge 数字项目 ID / Numeric CurseForge project ID |
| Secrets | `MODRINTH_TOKEN` | 创建、更新版本和同步介绍 / Create, update and sync · `VERSION_CREATE`, `VERSION_WRITE`, `PROJECT_WRITE` |
| Secrets | `CURSEFORGE_TOKEN` | 有权上传项目文件的 API 令牌 / API token with project upload access |

此流程需要在发布后添加附件，无法用于锁定发布后附件的不可变 Release。

This workflow adds assets after publication and requires releases that allow new assets at that point.

## 滚动发布 / Rolling releases

首次部署时，若旧 Release 仍占用 `beta` 或 `release`，在 Actions 的构建工作流选择 **Run workflow**，选定 `1.21.1` 分支，分别运行一次 `prepare=beta` 和 `prepare=release`。每次检查通过后，旧发布按原 Jar 版本及预发布状态归档，保留原提交和附件。核实永久标签、发布页和附件后删除临时入口标签。迁移不会向外部平台上传文件。保留默认 `check` 只执行检查。

If legacy releases still occupy the channel tags, use **Run workflow** on `1.21.1` once per occupied channel, selecting `beta` or `release` under `prepare`. After testing, the workflow archives each old release using its original JAR version and prerelease status, preserving its commit and assets. It verifies the permanent tag, release and asset before deleting the temporary tag. Migration skips external uploads. The default `check` only runs checks.

此后每次在 GitHub 新建 Release，选择 **Create new tag**，在 `1.21.1` 上创建 `beta` 或 `release`，在标题中填写版本号。工作流在检出时锁定 `1.21.1` 分支的最新提交。通过测试后，发布页改用永久标签，例如 `beta-0.0.2` 或 `v0.0.2`。确认归档成功后仅删除临时入口标签，下次重新创建同名标签。仓库须允许删除入口标签和编辑发布页。构建或归档失败时保留入口。外部平台上传失败可以直接重跑失败任务。

For each GitHub Release, use **Create new tag** to create `beta` or `release` on `1.21.1` and enter the version in the title. Checkout pins the tip of `1.21.1`. After testing, the release moves to a permanent tag such as `beta-0.0.2` or `v0.0.2`. After verification the workflow deletes only the temporary tag. Recreate it for the next release. Allow channel tag deletion and release edits. Failed builds or archiving keep the temporary tag. External upload jobs can be retried independently.

## 发布步骤 / Publishing

在 GitHub 发布 Release（也可从草稿发布）。工作流用 `-Pmod_version` 指定构建和测试版本，`gradle.properties` 仅提供本地默认值。仅推送标签、保存草稿或编辑正文不会触发上传。

Publish a GitHub Release, including from a draft. Actions sets the build and test version with `-Pmod_version`. The value in `gradle.properties` is a local default. Tag pushes, draft saves and edits do not trigger uploads.

版本号只取自发布时的 **Release title**。请按下表填写完整标题。显式渠道前缀优先，纯版本号仅在标签恰为 `release` 时发布正式版。标签中的数字一律忽略。

Only the original **Release title** supplies the version. Use a complete title as shown below. An explicit channel prefix takes precedence. A bare version selects stable only with the exact tag `release`. Digits in tags are ignored.

| 发布标题 / Release title | 构建版本 / Version | 渠道 / Channel | 上传至 / Destinations |
| --- | --- | --- | --- |
| `release 1.0.0` | `1.0.0` | 正式版 / Release · Latest | GitHub, Modrinth, CurseForge |
| `beta 1.0.1` | `1.0.1` | Beta | GitHub, Modrinth, CurseForge |
| 无版本号 / No version | `2026-12-31-1` | Beta | GitHub |

工作流上传 GitHub 附件后将标题改为统一的英中双语格式。重跑沿用发布事件中的原始标题。自动编号按北京时间的发布日期计算，每天从 1 开始。分支、PR 和手动检查使用 `0.0.0-ci.<运行序号>`。

After uploading the GitHub asset, Actions replaces the title with the standard English-first bilingual title. Retries use the original event title. Daily numbers start at 1 on the publication date in UTC+8. Branch, PR and manual checks use `0.0.0-ci.<run number>`.

正文填写手写说明即可。工作流会覆盖标题，保留自动区块之外的说明，并添加双语安装指引和按合并请求标签分类的更新记录。手写说明和 PR 标题保留原文。

Enter manual notes only. The workflow replaces the title, preserves text outside the generated block and adds bilingual installation instructions and changes grouped by PR labels. Manual text and PR titles retain their original language.

## 测试与重试 / Checks and retries

[Test and republish](workflows/release-tests.yml) runs Node tests for release scripts. A normal push to `1.21.1` changing only known release scripts or their tests republishes the most recently published GitHub Release (including betas) to Modrinth and CurseForge after tests pass. Both jobs verify the same JAR against its SHA-256. If that release lacks an eligible explicitly versioned JAR, both skip publication. PRs, forced pushes and mixed changes never trigger automatic republication.

[发布脚本测试与补发](workflows/release-tests.yml) 对发布脚本运行 Node 测试。普通推送到 `1.21.1` 且只修改已识别的发布脚本或其测试时，测试通过后自动向 Modrinth 和 CurseForge 补发最近发布的 GitHub Release（含 Beta）。两个任务分别校验同一份 JAR 的 SHA-256。如果该 Release 没有符合要求且明确指定版本号的附件，则跳过补发。PR、强制推送和混合改动均不会自动补发。

分支推送与 PR 共用 [mod.yml](workflows/mod.yml) 中的排除清单。仅修改文档、脚本等清单内文件时跳过 Gradle 构建和 GameTest。工作流 YAML 修改会触发完整检查。只要有一个文件未被排除，就会运行检查。手动运行和发布不受影响。

Branch pushes and PRs share the exclusion list in [mod.yml](workflows/mod.yml). Workflow YAML changes trigger the full build and GameTest suite. These checks run whenever any changed file falls outside the list. Manual runs and releases ignore these filters.

通过路径筛选的 PR 在新建、推送更新、重新打开或从草稿转为待审时都会执行全量 GameTest。失败断言可在 Actions 摘要中查看。此工作流在分支推送、PR 和默认手动运行时只构建和测试。发布也会执行相同检查。构建或 GameTest 失败时，GitHub 发布页面仍然可见，三个平台都不会收到新 Jar。检查 Actions 中的 `gametest-logs`。临时故障解决后选择 **Re-run failed jobs**。重跑上传任务复用已测试的附件。重新运行全部任务会重新检出分支，已归档的版本不能改指新提交。

PRs that pass the path filters run the full GameTest suite when opened, updated with new commits, reopened or marked ready for review. The Actions summary shows failed assertions. In this workflow, branch pushes, PRs and default manual runs only build and test. Releases run the same checks. A build or GameTest failure leaves the GitHub release page visible and blocks all three Jar uploads. Inspect `gametest-logs` in Actions. After a transient failure, select **Re-run failed jobs**. Retrying upload jobs reuses the tested artifact. A full rerun checks out the branch again and cannot replace an archived tag with a different commit.

指定版本的发布在 GitHub 上传成功后，两个外部平台独立上传。缺少配置会导致对应任务失败。若上传超时，先检查平台是否已收到文件，再仅重跑失败任务，避免重复提交。

For explicitly versioned releases, after GitHub succeeds, external uploads run independently. Missing configuration fails the affected job. After a timeout, check whether the platform received the file before retrying only failed jobs to avoid duplicate uploads.

参考 / References · [GitHub 触发事件 / Events](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#release) · [更新记录 / Release notes](https://docs.github.com/en/rest/releases/releases#generate-release-notes-content-for-a-release) · [Modrinth](https://docs.modrinth.com/api/operations/createversion/) · [CurseForge](https://support.curseforge.com/support/solutions/articles/9000197321-curseforge-upload-api)

## 重发相同版本 / Republishing the same version

沿用原版本标题，通过滚动入口新建 Release。若永久标签已被占用，新发布的 GitHub 标签追加 `-r<Release ID>`，JAR 内版本号保持不变。Modrinth 按版本号、Minecraft 版本和加载器匹配，文件相同则更新元数据，内容不同时先上传再切换主文件。旧文件会保留。如匹配到多个版本，工作流停止以防误改。

Use the same version title in a new rolling release. If the permanent tag is occupied, the new GitHub tag gets a `-r<release ID>` suffix without changing the JAR version. Modrinth matches version number, game version and loader. Identical files get metadata updates. Changed files are uploaded before switching the primary file. Older files remain available. Ambiguous matches stop the update.

CurseForge 的文件更新接口只能修改元数据。上传成功后，脚本将项目 ID、文件摘要和文件 ID 保存在 GitHub 发布正文的隐藏注释中。保留此注释以便复用相同文件。内容变化会创建新文件。历史上传或网络中断可能没有记录，重试前请核对作者后台。

CurseForge updates metadata only. After an upload, the workflow records the project ID, digest and file ID in a hidden GitHub release comment. Keep this comment to reuse identical files. Changed content creates a new file. Check the author dashboard before retrying uploads that predate these receipts or failed before a receipt was recorded.

## 项目介绍 / Project description

每个平台上传成功后立即独立同步，不等待另一平台。在 Actions → **同步项目介绍 / Sync project description** 中可选择单个平台单独补同步，无需重新发布。使用选定提交中的 [MOD_DESCRIPTION.md](../MOD_DESCRIPTION.md) 覆盖该项目的长介绍。仅正式版和指定版本的 Beta 同步。网页手写介绍会被替换，短摘要和版本日志不受影响。请使用绝对链接和公开的图片地址。空白文件不会上传。

Each successful upload independently triggers its own description sync. To sync without uploading a version, run **Sync project description** in Actions and select the platform. The workflow replaces the selected project description with [MOD_DESCRIPTION.md](../MOD_DESCRIPTION.md) from the selected commit. Only stable releases and explicitly versioned betas trigger automatic sync. Web edits will be replaced. Short summaries and version changelogs remain unchanged. Use absolute links and public image URLs. Blank files are rejected.

现有令牌还需允许编辑项目介绍，Modrinth 需要 `PROJECT_WRITE`。同步失败时选择 **Re-run failed jobs**，已成功上传的 Jar 无需重传。

Existing tokens also need permission to edit project descriptions, including `PROJECT_WRITE` on Modrinth. Choose **Re-run failed jobs** to retry failed syncs without repeating successful Jar uploads.

## 单独补发 CurseForge / Retry CurseForge

旧标签上的工作流会继续运行旧脚本。请在 Actions 选择 **单独补发 CurseForge / Retry CurseForge**，使用 `1.21.1` 分支，输入 GitHub 发布页对应的数字 Release ID。可通过 `gh api repos/{owner}/{repo}/releases/tags/beta --jq .id` 查询。此任务只补发明确指定版本的 JAR，校验 GitHub 附件的 SHA-256，不重新构建，不调用 Modrinth。补发成功后可另行同步介绍。若旧脚本未留下文件 ID，请先确认作者后台没有相同文件。

For a release created with an older workflow, run **Retry CurseForge** on `1.21.1` with the numeric GitHub release ID. Resolve it with `gh api repos/{owner}/{repo}/releases/tags/beta --jq .id`. The job verifies the published JAR against its GitHub SHA-256 digest and uploads only explicitly versioned builds. It skips rebuilding and Modrinth. Sync the description separately if needed. Check the author dashboard for duplicates if the old workflow left no file ID.

### 修复旧版 Modrinth 更新日志 / Reformat legacy Modrinth notes

在 **Sync project description** 中选择 `modrinth`，填写 Modrinth 版本 ID（不是版本号）。此模式仅更新指定版本的标题和旧模板日志，保留手写说明及附件，英文在前、简体中文在后。留空则同步项目长介绍。私有项目需要令牌能读取项目版本，修改日志需要 `VERSION_WRITE`。

Select `modrinth` in **Sync project description** and enter the Modrinth version ID, not the version number. This mode updates only the selected title and legacy changelog, placing English before Simplified Chinese. It preserves manual notes and files. Leave the ID empty to sync the project description. Private projects require access to list versions, and updating notes requires `VERSION_WRITE`.

## 本地验证 / Local verification

在仓库根目录使用 Node.js 24 运行以下命令。默认使用测试数据。设置 `TEST_JAR` 为本地 JAR 路径后，还会逐字节核对收到的文件。测试仅访问本机回环地址，无需令牌，不会发布文件。平台审核与真实 API 校验仍需单独确认。

Run from the repository root with Node.js 24. Set `TEST_JAR` to a local JAR path to check its bytes in place of the fixture. These tests use only loopback HTTP and need no credentials. They do not publish or verify acceptance by the live service.

```sh
node --test .github/scripts/*.test.mjs
```
