# Slyde

日本語話者用グライド入力キーボード．

アルテ日本語入力のローマ字入力を模倣したものになります．

## インストール

Android 8.0以降のarm64-v8a／x86_64端末に対応．[Releases](https://github.com/akky1023/Slyde/releases)からダウンロードしてください．

## 使い方

追記予定．

[カスタム辞書](docs/USER_DICTIONARY.md)は設定の「変換」から管理できます．Mozc／Google日本語入力のテキスト辞書を取り込めます．

## 使用している技術・ライセンス

Slyde本体は[MIT License](LICENSE)で公開しています．同梱の辞書・モデル・フォントなどには，それぞれのライセンスが適用されます．

- [Sumire](sumire-engine/README.md): 基本辞書・漢字変換コード
- [Mozc](docs/SYMBOLS.md): 記号・絵文字辞書
- [zenz](zenz/README.md): AI変換

ライセンス通知は[同梱ライセンス一覧](prototype/src/main/assets/licenses/)またはアプリ内`このアプリについて > ライセンス`からのいづれかで確認ください．

## その他

[ビルド・リリース手順](docs/RELEASE.md) · [フォント](docs/FONTS.md) · [入力記録ツール](docs/RECORDER.md)

## ClipClean

キーボードの設定メニューから「クリップボードのURLを整える」を選ぶと、コピー済みの対応URLから不要なパラメータを削除します。Androidの共有メニューでは「ClipClean で整理してコピー」を選べます。

Slydeの設定にある「ClipClean（URLパラメータ整理）」から、サービスや削除ルールを編集できます。単体版の設定はJSONでエクスポートして取り込めます。「削除前に最終遷移先を確認する」は初期状態でオフです。有効にしたサービスでは、整理時にHTTPSでリダイレクト先を確認します。
