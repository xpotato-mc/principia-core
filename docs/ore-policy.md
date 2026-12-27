# 鉱石の重複生成

サーバーまたはシングルプレイの初回起動後、ゲームを終了して `config/principia-ores.toml` を編集する。同じインスタンスの全ワールドに適用。再起動後、新たに生成するチャンクが対象。保存済みのブロックや他 MOD の設定ファイルには触れない。

`[tin]`、`[lead]`、`[phosphate]` は個別設定。起動ログの `[Principia ores]` で対象の配置 ID を確認する。判定はバイオームの生成設定を組み立てる時に行う。候補が何回も出たときは同じ操作を一度だけ記録する。

| mode | 動作 |
|---|---|
| CORE_FIRST | 既定。Core と同じバイオームで、高度設定と生成ブロック集合が一致し、配置回数も鉱脈サイズも Core の比較対象以下の外部配置を止める |
| EXTERNAL_FIRST | 高度設定が一致する同鉱種の外部配置がある場所だけ Core 側を止める。外部同士は統合しない |
| COEXIST | この鉱種の制御を停止する |
| DISABLE_CORE | この鉱種の Core 配置を外部の有無にかかわらず止める |

## 検出から漏れた場合

外部の配置が専用素材の供給元か確認する。次は架空の例。実際の ID に置き換え、既存の同名テーブルの値を編集する。

```toml
[tin]
mode = "CORE_FIRST"
extraBlocks = "example:tin_ore,example:deep_tin"
disableFeatures = "example:tin_vein"
keepFeatures = "example:rich_tin"
```

- extraBlocks は共通ブロックタグ c:ores/tin、c:ores/lead または c:ores/phosphate が欠けた際の補足。アイテム ID は使わない。
- disableFeatures は配置済みフィーチャーの ID。Core の供給がある地域で、指定配置の出力がすべて対象鉱種なら高度の違いを問わず止める。
- keepFeatures は自動停止から保護する配置 ID。同じ ID を両方に指定すると起動時にエラーになる。
- review は確認候補。別 ID の原鉱が必要な場合は残す。preserved-mixed-or-unknown は混合または不明な配置。既定では併存させる。auto-disable と manual-disable は外部側の停止、prefer-external は Core 側の停止。
- 対象は underground_ores 段階の名前付き minecraft:ore 配置。バニラ、独自生成、複数高度指定、他段階は制御しない。同じバイオームを使う別次元の区別はしない。供給量や外部レシピの自動判定は行わない。必要なら鉱種単位で DISABLE_CORE を使う。

## 消費の多い素材を増やす

たとえば鉛を大量に使う構成では既存の鉛欄を次のように変更する。

```toml
[lead]
mode = "CORE_FIRST"
attemptPercent = 200
```

鉱種別に10〜400の整数。既定100。0相当は DISABLE_CORE を使う。200なら通常地域で1回から2回、重点地域は合計3回から6回へ増える。150なら通常地域は1回か2回で平均1.5回。端数だけをワールド生成の乱数で決め、既定値では追加の乱数を消費しない。鉱脈の大きさとドロップ量は維持され、母岩の量や洞窟によって採れる量は変わる。外部配置に倍率は掛けない。

自動判定は各配置ごとに比較する。ログの attempts*100 は試行回数の100倍で、-1 は不明。複雑な配置、試行回数の多い配置、より大きい鉱脈は自動停止せず確認候補に残す。既に外部側で増量されている場合は EXTERNAL_FIRST でそちらを優先できる。供給元の合算による過剰生成にも注意する。
