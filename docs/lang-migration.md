# 语言文件迁移记录

旧 `.lang` 已转换为 UTF-8 JSON。保留旧 GUI、提示、死亡消息等显式翻译键，避免尚未迁移的代码丢失文字。能从注册代码确认的默认名称补充新版翻译键；未迁移内容的最终 ID 若有调整，需同步更新这些键。已有 JSON 的翻译优先保留。

| 原文件 | 新文件 | 原编码 | 原翻译条数 | 名称映射次数 | 最终条数 |
| --- | --- | --- | ---: | ---: | ---: |
| de_DE.lang | de_de.json | UTF-8 | 390 | 101 | 490 |
| en_US.lang | en_us.json | UTF-8 | 460 | 127 | 602 |
| es_ES.lang | es_es.json | UTF-8 | 122 | 70 | 191 |
| fi_FI.lang | fi_fi.json | Windows-1252 | 460 | 127 | 586 |
| fr_FR.lang | fr_fr.json | UTF-8 | 245 | 105 | 349 |
| pt_br.lang | pt_br.json | UTF-8 | 210 | 90 | 299 |
| ru_RU.lang | ru_ru.json | UTF-8 | 405 | 105 | 509 |
| ua_UA.lang | uk_ua.json | UTF-8 | 150 | 77 | 226 |
| zh_CN.lang | zh_cn.json | UTF-8 | 224 | 96 | 338 |

## 修正

- `fi_FI.lang` 使用 Windows-1252 解码，修复缺失等号的 `fluid.oxygenHappi` 为 `fluid.oxygen=Happi`。
- 乌克兰语使用 `uk_ua.json`，替代旧文件的 `ua_UA`。
- 未新增原语言中缺少的译文；缺失翻译由游戏回退到英语。

## 尚待对应内容迁移时确定的名称键

以下键已完整保留。包含旧 metadata 变体、材料或无法从当前注册代码确认对应关系的名称，未凭空分配新注册 ID。

- `item.battery.0.name`
- `item.battery.1.name`
- `item.circuitIC.0.name`
- `item.circuitIC.1.name`
- `item.circuitIC.2.name`
- `item.circuitIC.3.name`
- `item.circuitIC.4.name`
- `item.circuitIC.5.name`
- `item.circuitplate.0.name`
- `item.circuitplate.1.name`
- `item.dataUnit.0.name`
- `item.itemUpgrade.0.name`
- `item.itemUpgrade.1.name`
- `item.itemUpgrade.2.name`
- `item.itemUpgrade.3.name`
- `item.itemUpgrade.4.name`
- `item.itemUpgrade.5.name`
- `item.lens.0.name`
- `item.miscpart.0.name`
- `item.miscpart.1.name`
- `item.pressureTank.0.name`
- `item.pressureTank.1.name`
- `item.pressureTank.2.name`
- `item.pressureTank.3.name`
- `item.satellitePowerSource.0.name`
- `item.satellitePowerSource.1.name`
- `item.satellitePrimaryFunction.0.name`
- `item.satellitePrimaryFunction.1.name`
- `item.satellitePrimaryFunction.2.name`
- `item.satellitePrimaryFunction.3.name`
- `item.satellitePrimaryFunction.4.name`
- `item.satellitePrimaryFunction.5.name`
- `item.sawBlade.0.name`
- `item.wafer.0.name`
- `tile.Dilithium.name`
- `tile.amethyst.name`
- `tile.atmoshereTerraformer.name`
- `tile.blastFurnaceController.name`
- `tile.chipStorage.name`
- `tile.citrine.name`
- `tile.coil.dilithium.name`
- `tile.controlComp.name`
- `tile.dataPipe.name`
- `tile.emerald.name`
- `tile.energyPipe.name`
- `tile.landingPad.name`
- `tile.liquidHatch.name`
- `tile.liquidPipe.name`
- `tile.loader.0.name`
- `tile.loader.1.name`
- `tile.loader.2.name`
- `tile.loader.3.name`
- `tile.loader.4.name`
- `tile.loader.5.name`
- `tile.loader.6.name`
- `tile.lunaranalyser.name`
- `tile.placeHolder.name`
- `tile.rfOutput.name`
- `tile.ruby.name`
- `tile.sapphire.name`
- `tile.spaceLaser.name`
- `tile.wulfentite.name`

## 已有 JSON 优先保留的差异

- `zh_cn` / `block.advancedrocketry.charcoallog`：旧值 "碳化树"，保留 "炭化原木"。

## 校验

逐文件校验全部原翻译键与值、已有 JSON 翻译、UTF-8 解码及 JSON 解析。旧文件仅在全部校验通过后删除。本次未启动游戏。
