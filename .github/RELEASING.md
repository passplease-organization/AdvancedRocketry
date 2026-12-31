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
| Secrets | `MODRINTH_TOKEN` | 有权创建版本的令牌 / Token with permission to create versions |
| Secrets | `CURSEFORGE_TOKEN` | 有权上传项目文件的 API 令牌 / API token with project upload access |

此流程需要在发布后添加附件，无法用于锁定发布后附件的不可变 Release。

This workflow adds assets after publication and requires releases that allow new assets at that point.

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

分支推送与 PR 共用 [mod.yml](workflows/mod.yml) 中的排除清单。仅修改文档、工作流等清单内文件时跳过检查。只要有一个文件未被排除，就会运行检查。手动运行和发布不受影响。

Branch pushes and PRs share the exclusion list in [mod.yml](workflows/mod.yml). Checks run whenever any changed file falls outside the list. Manual runs and releases ignore these filters.

所有目标分支的 PR 在新建、推送更新、重新打开或从草稿转为待审时都会执行全量 GameTest。失败断言可在 Actions 摘要中查看。分支推送、PR 和手动运行只构建和测试。发布也会执行相同检查。构建或 GameTest 失败时，GitHub 发布页面仍然可见，三个平台都不会收到新 Jar。检查 Actions 中的 `gametest-logs`。临时故障解决后选择 **Re-run failed jobs**。重跑沿用原提交，源码修复需要发布包含修复的新提交。

PRs targeting any branch run the full GameTest suite when opened, updated with new commits, reopened or marked ready for review. The Actions summary shows failed assertions. Branch pushes, PRs and manual runs only build and test. Releases run the same checks. A build or GameTest failure leaves the GitHub release page visible and blocks all three Jar uploads. Inspect `gametest-logs` in Actions. After a transient failure, select **Re-run failed jobs**. Retries use the original commit. Code fixes require a release targeting the corrected commit.

指定版本的发布在 GitHub 上传成功后，两个外部平台独立上传。缺少配置会导致对应任务失败。若上传超时，先检查平台是否已收到文件，再仅重跑失败任务，避免重复提交。

For explicitly versioned releases, after GitHub succeeds, external uploads run independently. Missing configuration fails the affected job. After a timeout, check whether the platform received the file before retrying only failed jobs to avoid duplicate uploads.

参考 / References · [GitHub 触发事件 / Events](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#release) · [更新记录 / Release notes](https://docs.github.com/en/rest/releases/releases#generate-release-notes-content-for-a-release) · [Modrinth](https://docs.modrinth.com/api/operations/createversion/) · [CurseForge](https://support.curseforge.com/support/solutions/articles/9000197321-curseforge-upload-api)

## 项目介绍 / Project description

两个平台的版本都上传成功后，独立任务使用发布提交中的 [MOD_DESCRIPTION.md](../MOD_DESCRIPTION.md) 覆盖两个项目的长介绍。仅正式版和指定版本的 Beta 同步。网页手写介绍会被替换，短摘要和版本日志不受影响。请使用绝对链接和公开的图片地址。空白文件不会上传。

After both version uploads succeed, separate jobs replace both project descriptions with [MOD_DESCRIPTION.md](../MOD_DESCRIPTION.md) from the release commit. Only stable releases and explicitly versioned betas trigger this sync. Web edits will be replaced. Short summaries and version changelogs remain unchanged. Use absolute links and public image URLs. Blank files are rejected.

现有令牌还需允许编辑项目介绍，Modrinth 需要 `PROJECT_WRITE`。同步失败时选择 **Re-run failed jobs**，已成功上传的 Jar 无需重传。

Existing tokens also need permission to edit project descriptions, including `PROJECT_WRITE` on Modrinth. Choose **Re-run failed jobs** to retry failed syncs without repeating successful Jar uploads.
