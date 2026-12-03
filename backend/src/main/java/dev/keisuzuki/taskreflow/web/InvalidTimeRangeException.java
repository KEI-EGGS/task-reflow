package dev.keisuzuki.taskreflow.web;

/**
 * 時間帯の終了が開始以前のときに投げる．
 * 稼働時間と固定イベントの両方が使うので，どちらのパッケージにも置かない．
 */
public class InvalidTimeRangeException extends RuntimeException {

    public InvalidTimeRangeException() {
        super("終了は開始より後にしてください");
    }
}
