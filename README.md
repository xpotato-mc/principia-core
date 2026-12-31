# Principia: Core

[![Release](https://img.shields.io/badge/Release-0.1.13-268555)](https://github.com/xpotato-mc/principia-core/releases/tag/v0.1.13) ![Minecraft Java](https://img.shields.io/badge/Minecraft_Java-1.21.1-507C3C) ![Fabric](https://img.shields.io/badge/Fabric-0.16.14-777777) ![NeoForge](https://img.shields.io/badge/NeoForge-21.1.268-C65620) [![License](https://img.shields.io/badge/License-Modpack_exception-555)](LICENSE)

スズ、リン鉱石、ボーキサイトなど42種の地下資源を追加し、Principiaシリーズで素材の規格や加工結果を共有します。Core と Material Lib で鉱石を採掘し、手に持った素材の規格を調べられます。

**[配布JARとリリースノート](https://github.com/xpotato-mc/principia-core/releases/tag/v0.1.13)**

## 開発版 0.1.14-dev.3

[Material Lib 0.3.0-dev.2](https://github.com/xpotato-mc/material-lib/releases/tag/v0.3.0-dev.2) を推奨します。実行時は Material Lib 0.2.0 以上 0.4.0 未満に対応し、古いカタログにない参考値は表示しません。ビルドのバージョンと SHA-256 は固定します。

Weather 併用時は [Weather 0.1.7-dev.1](https://github.com/xpotato-mc/principia-weather/releases/tag/v0.1.7-dev.1) を使います。正式版 Weather 0.1.6 は Core 0.1.13 専用です。

`/xpmaterial` は金属インゴット、Strata の14樹種の原木・板材や梁、石材4系統の参考物性を表示します。参照例には reference と条件を表示します。参照例だけではコマンドの戻り値は 0 です。地下資源42種については通常鉱石・深層鉱石・原鉱・原鉱ブロックで代表的な構成鉱物や岩石の例を表示します。表示される密度や理想組成は採掘物のかさ密度、品位、製錬歩留まりを意味しません。新規登録時は OreGameTests が全4形態の参照漏れを検査します。

比率の単位 1 は 0.1 なら10%です。モース硬度はひっかき硬さの順序で、ブロックの破壊時間には変換しません。

木材は原木の含水量・樹皮やブロック体積を含まない資料値です。ハンノキ、ユーカリ、カラマツにはそれぞれレッドアルダー、ジャラ、ヨーロッパカラマツを例示し、温泉華には石灰華を例示します。[物性一覧と出典](https://github.com/xpotato-mc/material-lib/blob/v0.3.0-dev.2/docs/materials.md)

## 正式版の導入

Java 21 と Minecraft 1.21.1 を使用します。NeoForge 21.1.268 または Fabric Loader 0.16.14 と Fabric API 0.116.5+1.21.1 を用意し、サーバーとクライアントに同じローダー・同じ版を入れてください。

- [Material Lib 0.2.0](https://github.com/xpotato-mc/material-lib/releases/tag/v0.2.0)
- [Core 0.1.13](https://github.com/xpotato-mc/principia-core/releases/tag/v0.1.13)

Core 0.1.12 以前の内蔵版と併用できません。既存ワールドはバックアップし、古い Core と Weather は外してください。鉱石は新しいチャンクに生成されます。Fabric の鉱石設定は config/principia-ores.properties に記述します。例は tin.attemptPercent=100 と tin.mode=CORE_FIRST です。変更後は再起動してください。

MOD ID は `xpotato_core` です。更新時には古いCoreのJARを外してください。ほかのMODがCoreの特定バージョンを要求する場合は、対応版を揃えてください。

| やりたいこと | 必要な構成 |
|---|---|
| 地下資源の採掘、素材の確認 | Core と Material Lib |
| 外気の測定、暦、矢への風の影響 | 上記に加えて[Weather 0.1.6](https://github.com/xpotato-mc/principia-weather/releases/tag/v0.1.6) |
| 風に合わせた音や吊り看板の揺れ | NeoForge で上記に加えてクライアントに [Ambience](https://github.com/xpotato-mc/principia-ambience) |
| 製紙・圧搾・動力加工 | 別モジュールの [Artisans](artisans/press.md) と対応する依存MOD。Core には設備を含みません |

## 手に持った素材を調べる

ワールドを開き、メインハンドにアイテムを持って `/xpmaterial` を実行する。サーバーが所持品を読み取り、実行者だけに結果を返す。アイテムやレシピは変更しない。

| 入力 | 結果 |
|---|---|
| 紙、ガラス、銅インゴット | 順に mat:paper_plain、mat:glass_raw、mat:cu_standard を規格として確定 |
| 晒し紙 | mat:paper_washed |
| 未対応の規格IDを明示したもの | UNKNOWN_SPEC。標準品への読み替えを止める |
| 固有定義がなく c:ingots/copper または c:glass_blocks/colorless に該当 | 材料候補を表示。品質、寸法、回収量は未確定 |
| 複数のタグが異なる材料を示す | CONFLICT |
| 空の手、登録のないアイテム | EMPTY、UNREGISTERED |
| 金床での改名など未対応の変更があるもの | UNSUPPORTED_STATE |

規格指定がない標準状態では固有定義を優先する。無色ガラスの組成はタグから確定できないため、ソーダ石灰ガラスは候補に留める。コマンドの戻り値は規格確定時だけ 1。試験用の合成値はゲームには読み込まない。

## 地下資源42種

全42種に通常岩、深層岩、原鉱、原鉱ブロックを用意した。原鉱9個を作業台で1ブロックにまとめ、元の9個に戻せる。クリエイティブの天然ブロック、材料、建築ブロックで確認できる。石のツルハシ以上で原鉱、シルクタッチなら鉱石ブロックを取得する。幸運は原鉱のみに適用する。新規チャンクで自然生成する。生成済みチャンクの再生成は行わない。

設計上の `phosphate_rock` はゲーム内で `xpotato_core:phosphate_ore`、`xpotato_core:deepslate_phosphate_ore`、`xpotato_core:raw_phosphate` を使う。全42種に `c:ores` と `c:raw_materials` の対応するタグを提供する。

### 16×16テクスチャ

![各組は通常岩・深層岩・原鉱・原鉱ブロックの順](docs/ores.png)

左上から表の順に、各組は通常岩、深層岩、原鉱、原鉱ブロック。[鉱床の形状・共産・互換性](docs/deposits.md)を参照。

| 1列 | 2列 | 3列 | 4列 | 5列 |
|---|---|---|---|---|
| スズ鉱石 | リン鉱石 | ボーキサイト | 亜鉛鉱石 | 鉛鉱石 |
| 銀鉱石 | ニッケル鉱石 | クロム鉄鉱 | マンガン鉱石 | タングステン鉱石 |
| モリブデン鉱石 | コバルト鉱石 | イルメナイト | リチウム鉱石 | 黒鉛 |
| 自然硫黄 | 蛍石 | 岩塩 | カリ鉱石 | 石膏 |
| 石灰岩 | ドロマイト | 珪砂 | カオリン | 長石 |
| 雲母 | 黄土 | 白金鉱石 | 希土類鉱石 | マグネサイト |
| ジルコン | ざくろ石 | コランダム | 緑柱石 | ホウ酸塩鉱石 |
| 黄鉄鉱 | 黄銅鉱 | 辰砂 | ウラン鉱石 | 閃亜鉛鉱 |
| 方鉛鉱 | 硝石 | | | |

模様は角柱、板状結晶、粒、割れ目、立方体、帯、脈、細砂の8種類。配置と明暗も変え、色だけに頼らず見分けられるようにする。ゲーム向けの図案で、実物の鉱物同定には使えない。黄鉄鉱には金に近い黄銅色と角ばった結晶を組み合わせた。

Node.js 22 以降で `node tools/ore_textures.mjs --check` を実行すると、42種の配置マスクの重複と画像の一致を検査する。引数なしで168枚と見本を再生成する。登録・分布・タグ・レシピは `python3 tools/ore_generation.py` で同じ資源表から生成する。

Material Lib 0.2.0 は14素材の比熱・熱伝導率、湿り空気の密度計算、単体16元素の密度と融点を提供する。含有元素から鉱石そのものの物性を推定する処理は含まない。

熱交換は `HeatExchange.tick` で有限の二物体を1 tick ずつ扱う。熱容量は質量と比熱の積。熱コンダクタンスと温度差から移動量を求め、平衡温度で止める。どちらかが停止中なら移動量はゼロ。接触順と両側の一括更新は呼び出す設備が担当する。相変化やワールド全体の熱拡散は扱わない。

### 鉱石の生成と他MODとの調整

スズは Y −16〜96、鉛は Y −48〜48 で山岳と吹きさらしの丘、リン鉱石は Y 24〜80 で海岸・海洋・河川に多く分布する。この3種は地上バイオームで各1回、対象地域でさらに2回配置を試す。[全42種の分布と試行数](docs/minerals.md)は調整中。砂鉱帯では砂・赤い砂・砂利も置換対象に含む。除外するバイオームは xpotato_core:no_geology に追加する。

[重複の自動検出と個別設定](docs/ore-policy.md)は Core 優先が既定。他MODの設定は変更しない。外部の供給元を優先する場合は CI の optional-geology-overrides から 該当する `disable-core-<設定キー>.zip` を取り出し、ワールドのデータパックとして有効化してから新しい地域を生成する。外部MOD未導入の場合は対象鉱種が生成されなくなる。


## 開発と検証

JDK 21 を使用します。Windows では `./gradlew` を `gradlew.bat` に読み替えてください。

- `./gradlew -Ppure check` でゲームを起動せずに契約テストを実行します。
- `./gradlew :neoforge:build :weather:build` で `neoforge/build/libs` と `weather/build/libs` にJARを生成します。
- `./gradlew :neoforge:runGameTestServer` でサーバー側の連携を検証します。
- `./gradlew :neoforge:publish` でローカルの `build/maven` に `dev.xpotato.mc:core-neoforge-1.21.1:0.1.14-dev.3` を出力します。

[素材の保存と加工仕様](PROCESSING.md) · [依存ソースの固定方法](vendor/README.md) · [工房の動力](docs/workshop-power.md) · [栽培と発酵](docs/cultivation-ferment.md)

## 利用条件

[LICENSE](LICENSE) に従い、公式JARを未改変のままMODパックに同梱できます。元のファイル名と権利表示を保ち、パックの説明またはクレジットに作者名とプロジェクトへのリンクを掲載してください。単体の再配布や改変版の公開は許可していません。

## 配布用JARの検査

[命名規則と公開前の検査手順](JAR-NAMING.md)を参照してください。

Fabric 版は `./gradlew -p fabric build` で作成します。Material Lib は同じローダーの公式配布物を取得し、SHA-256 を照合します。
