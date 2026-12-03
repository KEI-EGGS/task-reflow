package dev.keisuzuki.taskreflow.event;

/**
 * 指定された ID の予定が，そのユーザーのものとして存在しないときに投げる．
 * 固定イベントと繰り返しイベントの両方で使う．他人の予定を指定した場合も，存在しないものとして扱う．
 */
public class EventNotFoundException extends RuntimeException {

    public EventNotFoundException(long id) {
        super("予定が見つかりません（id = " + id + "）");
    }
}
