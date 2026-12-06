# ClipClean

GoのURL整理処理とAndroid画面の取り込み元はClipCleanの `cd29a0879ecb6f0ac1b33ad1c0cabdb3ab56079b` です。Goモジュールは `go/` に収録し、Gradleが固定バージョンのGo MobileでJNIライブラリを生成します。[ClipCleanのソース](https://github.com/akky1023/clipclean/tree/cd29a0879ecb6f0ac1b33ad1c0cabdb3ab56079b)

Android側ではSlydeの設定画面から開くActivityと共有先を登録し、IMEのメニューからも同じクリップボード操作を呼び出します。利用するClipCleanの設定はSlyde内で共通です。

Go側のテストは `go/` で `go test ./...` を実行します。
