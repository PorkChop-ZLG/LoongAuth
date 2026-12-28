# LoongAuth 1.1.0 双平台提交说明

本文供 PorkChop-ZLG 自用。英文稿里的 Summary 与 Description 分别填写，复制时略去 HTML 注释。中文稿只供核对。两个平台只上传 `loongauth-1.1.0.jar` 作为模组文件，资料 ZIP 和预览 HTML 留在本地。尚未向平台提交。

## 先确认 Modrinth 公开收录资格

按 [Modrinth 内容规则第 6 节](https://modrinth.com/legal/rules/) 和 [AI 使用与披露说明](https://support.modrinth.com/en/articles/16551575-disclosure-and-usage-of-ai)，使用此次英文稿需要勾选 **Contains AI-generated content**。英文正文已经说明 ChatGPT 参与代码和文案。平台还限制以生成式 AI 产出为主体的项目公开收录。设计、提示与测试本身不计入该平台认定的人工制作内容。

根据本次开发过程，大量实现由 AI 编写，当前无法确认有足够比例的人工制作内容。若代码全部或项目主体由 AI 生成，请勿按可公开收录项目提交。可先向审核团队说明贡献构成，了解是否适用非公开列出（Unlisted）。披露并不自动获得公开收录资格。

Modrinth 对图标、横幅、描述和图库均限制 AI 生成或衍生图片。现有龙纹锁是按先前参考稿用代码重绘，来源存在风险，本包只把它作为 CurseForge 头像候选。Modrinth 可先留空或使用来源明确的人工原创图标。图库使用原版游戏直接截图，没有生成式补画或合成界面。

## 填写资料

| 字段 | CurseForge | Modrinth |
| --- | --- | --- |
| 项目名 | LoongAuth | LoongAuth |
| 建议短名 | loongauth | loongauth |
| 类型与主分类 | Minecraft Mods · Server Utility | Mod · Utility |
| 正文与简介 | [英文](CurseForge.md) · [中文核对](CurseForge.zh-CN.md) | [英文](Modrinth.md) · [中文核对](Modrinth.zh-CN.md) |
| 运行环境 | 服务端安装，LAN 时装在房主端 | Server required · Client optional，普通访客免装，房主可装在客户端开 LAN |
| 许可 | MIT | MIT |
| 作者 | PorkChop-ZLG | PorkChop-ZLG |
| 头像 | [400 × 400 PNG](images/loongauth-curseforge-400.png) | 见上方图片来源说明 |

短名以各平台实际可用性为准。项目字段参考 [CurseForge 创建指南](https://support.curseforge.com/support/solutions/articles/9000197241-creating-and-submitting-a-project)、[审核规则](https://support.curseforge.com/support/solutions/articles/9000197279-moderation-policies)及 [Modrinth 项目字段](https://docs.modrinth.com/api/operations/createproject/)。建议使用 Markdown 编辑器。正文中有 5 个默认收起的区域，分别为玩家指令、账号与服务器管理、IP 查询、服主专属指令和默认配置。

## 复制与配图

1. 在离线页选择目标平台和英文稿，分别复制简介与正文。ZIP 内 `English/<平台>/Description.md` 与未填图链时的复制结果一致。中文稿只供审阅。
2. 离线页与 docs 下的 Markdown 按 01 登录、06 登录成功、03 邀请注册的顺序配图。线上使用时，可先上传图片，再在离线页的“设置正文图片链接”填入当前平台的 HTTPS 图片直链，重新复制正文。未填写的图不会插入，图库可单独上传。两个平台的图链分别填写，刷新后清空。请勿直接把 docs 下的本地图片路径粘贴到平台。
3. 在平台预览中检查表格、指令参数和图片。[Modrinth 的正文组件](https://github.com/modrinth/code/blob/main/packages/ui/src/components/base/MarkdownBody.vue)有折叠区样式。[CurseForge 编辑器说明](https://support.curseforge.com/support/solutions/articles/9000199552)提供 Markdown 选项，但未明确承诺保留折叠标签。如出现原始标签或所有表格平铺，可使用离线页的精简备用稿，或 ZIP 内的 `English/CurseForge/Description-compact.md`。该稿保留服主手册链接。

## 项目链接

- 源码 — https://github.com/PorkChop-ZLG/LoongAuth
- 问题反馈 — https://github.com/PorkChop-ZLG/LoongAuth/issues
- 英文手册 — https://github.com/PorkChop-ZLG/LoongAuth/blob/main/docs/Setup.md
- 认证 API — https://github.com/PorkChop-ZLG/LoongAuth/blob/main/docs/API.en.md
- 第三方声明 — https://github.com/PorkChop-ZLG/LoongAuth/blob/main/THIRD_PARTY_NOTICES.md

## 版本上传

- 文件显示名建议用 `LoongAuth 1.1.0 for NeoForge 1.21.1`，版本号 `1.1.0`。按正式版准备，选择 Release。
- 游戏版本只选 Minecraft 1.21.1，加载器只选 NeoForge。对应 NeoForge 最低版本 21.1.236。Java 21。
- 文件为 `loongauth-1.1.0.jar`。SHA-256 为 `c82ee3b5e416565c61715845d95765c2c455390b72b431c4b17a9ea6aff78bc2`。
- 无额外必装前置模组。SQLite JDBC 3.49.1.0、Bouncy Castle 1.84 已内置并附许可。不要作为玩家必装模组列出。若平台存在明确匹配的 AuthShield 项目，标注为 Incompatible，勿选同名无关项目。
- [英文版本说明](Release-1.1.0.md) · [中文核对](Release-1.1.0.zh-CN.md)。介绍相对 LoongAuth 1.0 的变更，无需假定 1.0 曾在平台上发布。

## 图库

[英文标题与图注](Gallery.md) · [中文核对](Gallery.zh-CN.md)。建议首图用 01，接着上传注册、邀请和多语言提示。05 与 06 适合连续展示倒计时与登录成功。只放三张时推荐 01、02、03。图片均小于 [Modrinth 单张图库限制](https://docs.modrinth.com/api/operations/addgalleryimage/)。

截图来自本地回环隔离服。服务端运行 LoongAuth 1.1.0 成品和 NeoForge 21.1.268，访客使用 Minecraft 1.21.1 开发客户端和本地截图工具，未安装 LoongAuth。使用原版村庄、游戏内时间设置和测试账号。邀请图临时启用 INVITE，红色倒计时图将登录时限临时改成 30 秒。发布图保留游戏直接保存的原始 PNG。没有使用运营服账号、密码、邀请码或 IP。
