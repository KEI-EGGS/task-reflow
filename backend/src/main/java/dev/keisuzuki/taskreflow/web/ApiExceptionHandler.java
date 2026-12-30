package dev.keisuzuki.taskreflow.web;

import dev.keisuzuki.taskreflow.event.EventNotFoundException;
import dev.keisuzuki.taskreflow.event.InvalidDateRangeException;
import dev.keisuzuki.taskreflow.task.TaskNotFoundException;
import java.util.HashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * すべての @RestController で共通に使う例外処理．
 * 例外の種類ごとに，クライアントに返す HTTP ステータスと本文を決める．
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    /**
     * 入力の検証に失敗したときの応答を組み立てる．
     * アノテーションの message 属性に書いた文をそのまま返すので，画面はこれを項目の下に出せる．
     *
     * @param e 失敗した項目と，その理由を保持している例外
     * @return 項目名 → エラーメッセージ の対応表．例 {"title": "タスク名を入力してください"}
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleValidationError(MethodArgumentNotValidException e) {
        Map<String, String> errors = new HashMap<>();
        for (FieldError error : e.getBindingResult().getFieldErrors()) {
            // 1つの項目で複数の制約が同時に失敗しうる．画面には1項目1行しか出せないので，先の1つだけ残す．
            errors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        return errors;
    }

    /**
     * 存在しないタスクを指定されたときの応答を組み立てる．
     * 項目に紐づかないエラーなので，キーは項目名ではなく message 固定にする．
     *
     * @param e 見つからなかった ID をメッセージに含んでいる例外
     * @return {"message": "タスクが見つかりません（id = 99）"}
     */
    @ExceptionHandler(TaskNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> handleTaskNotFound(TaskNotFoundException e) {
        return Map.of("message", e.getMessage());
    }

    /**
     * 取得する期間の指定が逆転しているときの応答を組み立てる．
     *
     * @param e 指定された from と to をメッセージに含んでいる例外
     * @return {"message": "期間の指定が逆です（from = ... ， to = ...）"}
     */
    @ExceptionHandler(InvalidDateRangeException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleInvalidDateRange(InvalidDateRangeException e) {
        return Map.of("message", e.getMessage());
    }

    /**
     * 時間帯の終了が開始以前のときの応答を組み立てる．
     * キーを項目名にするので，画面は入力の検証エラーと同じく endTime の下に出せる．
     *
     * @param e 画面に出す文をメッセージに持つ例外
     * @return {"endTime": "終了は開始より後にしてください"}
     */
    @ExceptionHandler(InvalidTimeRangeException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleInvalidTimeRange(InvalidTimeRangeException e) {
        return Map.of("endTime", e.getMessage());
    }

    /**
     * 曜日の指定が範囲の外のときの応答を組み立てる．
     * URL のパスの値で，入力項目に紐づかないので，キーは message 固定にする．
     *
     * @param e 指定された曜日をメッセージに含んでいる例外
     * @return {"message": "曜日は 0〜6 で指定してください（dayOfWeek = 9）"}
     */
    @ExceptionHandler(InvalidDayOfWeekException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleInvalidDayOfWeek(InvalidDayOfWeekException e) {
        return Map.of("message", e.getMessage());
    }

    /**
     * 存在しない予定を指定されたときの応答を組み立てる．
     *
     * @param e 見つからなかった ID をメッセージに含んでいる例外
     * @return {"message": "予定が見つかりません（id = 99）"}
     */
    @ExceptionHandler(EventNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> handleEventNotFound(EventNotFoundException e) {
        return Map.of("message", e.getMessage());
    }
}
