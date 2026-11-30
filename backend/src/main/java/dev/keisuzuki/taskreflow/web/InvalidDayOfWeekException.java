package dev.keisuzuki.taskreflow.web;

/**
 * URL のパスで受け取った曜日が 0〜6 の外のときに投げる．
 */
public class InvalidDayOfWeekException extends RuntimeException {

    public InvalidDayOfWeekException(int dayOfWeek) {
        super("曜日は 0〜6 で指定してください（dayOfWeek = " + dayOfWeek + "）");
    }
}
