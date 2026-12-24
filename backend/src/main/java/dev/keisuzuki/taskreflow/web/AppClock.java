package dev.keisuzuki.taskreflow.web;

import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.stereotype.Component;

/**
 * アプリにとっての「今日」を返す．日付の判定はここを通し，LocalDate.now() を直接書かない．
 * 本番のサーバーは UTC で動くので，タイムゾーンを指定しない LocalDate.now() は，日本の 0〜9 時に前日を返す．
 */
@Component
public class AppClock {

    private static final ZoneId ZONE = ZoneId.of("Asia/Tokyo");

    public LocalDate today() {
        return LocalDate.now(ZONE);
    }
}
