# Slyde

日本語話者用グライド入力キーボード．

アルテ日本語入力のローマ字入力を模倣したものになります．

## インストール

Android 8.0以降のarm64-v8a／x86_64端末に対応．[Releases](https://github.com/akky1023/Slyde/releases)からダウンロードしてください．

## 使い方

追記予定．

[カスタム辞書](docs/USER_DICTIONARY.md)は設定の「変換」から管理できます．Mozc／Google日本語入力のテキスト辞書を取り込めます．

## ClipClean

Slydeの設定からClipCleanを開き、「コピーしたURLを自動で整理する」をオンにできます。Slydeが既定のキーボードで、IMEサービスが動作している間にコピーを検知します。この設定の初期値はオフです。サービスの設定で最終遷移先の確認をオンにしている場合は、自動整理時もHTTPSで確認します。

私のプロジェクトの[ClipClean](https://github.com/akky1023/clipclean/)を組み込んでみています．一応デモなのでたいしてUIが見やすくないのですが，とりあえず使えはするはずです．使い方はそちらのREADMEを参照してください．

## 使用している技術・ライセンス

Slyde本体は[MIT License](LICENSE)で公開しています．同梱の辞書・モデル・フォントなどには，それぞれのライセンスが適用されます．

- [Sumire](sumire-engine/README.md): 基本辞書・漢字変換コード
- [Mozc](docs/SYMBOLS.md): 記号・絵文字辞書
- [zenz](zenz/README.md): AI変換

ライセンス通知は[同梱ライセンス一覧](prototype/src/main/assets/licenses/)またはアプリ内`このアプリについて > ライセンス`からのいづれかで確認ください．

## その他

[ビルド・リリース手順](docs/RELEASE.md) · [フォント](docs/FONTS.md) · [入力記録ツール](docs/RECORDER.md)
