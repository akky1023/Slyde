# ClipClean

GoのURL整理処理とAndroid画面の取り込み元はClipClean v1.1.0（`f4ffbbdb26e515ecb0523cbe8802fdd206045201`）です。Goモジュールは `go/` に収録し、Gradleが固定バージョンのGo MobileでJNIライブラリを生成します。[ClipClean v1.1.0のソース](https://github.com/akky1023/clipclean/tree/v1.1.0)

Android側ではSlydeの設定画面から開くActivityと共有先を登録し、IMEのメニューからも同じクリップボード操作を呼び出します。利用するClipCleanの設定はSlyde内で共通です。

Slydeでは、組み込みサービスの個別ルールが旧設定の移行で空になった場合も、サービス名や対象URLを編集できます。

Go側のテストは `go/` で `go test ./...` を実行します。
