package dev.keisuzuki.taskreflow.event;

import dev.keisuzuki.taskreflow.web.AppClock;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 繰り返しイベントの定義と，そこから生成される固定イベントの実体を，まとめて扱う処理．
 * 2つのテーブルを続けて書き換えるので，Repository ではなくここにトランザクションの境界を置く．
 */
@Service
public class RecurringEventService {

    private final RecurringEventRepository recurringEventRepository;
    private final FixedEventRepository fixedEventRepository;
    private final AppClock appClock;

    public RecurringEventService(
            RecurringEventRepository recurringEventRepository,
            FixedEventRepository fixedEventRepository,
            AppClock appClock) {
        this.recurringEventRepository = recurringEventRepository;
        this.fixedEventRepository = fixedEventRepository;
        this.appClock = appClock;
    }

    /**
     * まだ to まで実体を生成していない定義について，to までの実体を生成する．
     *
     * <p>定義ごとの生成の起点は，一度も生成していなければ今日，生成済みなら「生成済みの最終日の翌日」．
     * 起点を取得する期間の開始にすると，定義を作ったときにどの週を表示していたかで結果が変わる．
     * 生成済みの期間には二度と手を入れない．利用者が1件だけ消した実体（その週だけ休み）を，
     * 次の取得で作り直してしまわないようにするため．
     *
     * <p>実体の INSERT と generated_until の更新を1つのトランザクションで行う．
     * 途中で失敗したときは全部を取り消し，一部の週だけ実体がある状態を残さない．
     *
     * @param to 取得しようとしている期間の終了（この日を含む）
     */
    @Transactional
    public void expandUntil(long userId, LocalDate to) {
        LocalDate today = appClock.today();
        for (RecurringEvent definition : recurringEventRepository.findNotGeneratedUntil(userId, to)) {
            LocalDate start = definition.generatedUntil() == null
                    ? today
                    : definition.generatedUntil().plusDays(1);
            // 一度も生成していない定義で，過去の期間を取得したとき．ここで印を付けると，
            // 次の取得の起点が「過去の印の翌日」になり，今日より前に実体ができてしまう
            if (start.isAfter(to)) {
                continue;
            }
            for (LocalDate date = firstOccurrence(start, definition.dayOfWeek());
                    !date.isAfter(to);
                    date = date.plusWeeks(1)) {
                fixedEventRepository.insertGenerated(definition, date);
            }
            recurringEventRepository.advanceGeneratedUntil(definition.id(), to);
        }
    }

    /**
     * 繰り返しイベントの定義を削除する．生成済みの実体は，今日を境に扱いを分ける．
     * 今日より前の実体は単発の予定として残し，今日以降の実体は定義と一緒に消す．
     *
     * <p>実体を先に処理し，定義を最後に消す．定義を参照する実体が残っていると，
     * 外部キー制約で定義の削除が失敗するため．
     *
     * <p>3つの書き込みを1つのトランザクションで行う．途中で失敗したときは全部を取り消し，
     * 実体だけが切り離されたり消えたりして定義が残る状態を作らない．
     *
     * @throws EventNotFoundException 指定した ID の定義が無いとき
     */
    @Transactional
    public void delete(long userId, long id) {
        // 2つの書き込みが別々に今日を取ると，日付が変わる瞬間にどちらにも入らない実体が出る
        LocalDate today = appClock.today();
        fixedEventRepository.detachGeneratedBefore(userId, id, today);
        fixedEventRepository.deleteGeneratedFrom(userId, id, today);
        if (!recurringEventRepository.delete(userId, id)) {
            throw new EventNotFoundException(id);
        }
    }

    /**
     * 繰り返しイベントの定義を書き換える．生成済みの実体は，今日を境に扱いを分ける．
     * 今日より前の実体には触らず，今日以降の実体を新しい内容に合わせる．
     *
     * <p>合わせ方は，曜日が変わるかどうかで分ける．
     * 変わらなければ，今ある実体の名前や時刻をその場で書き換える．利用者が1件だけ消した日は消えたまま残る．
     * 変わるなら，今日以降の実体を消して，生成済みの印を昨日に戻す．次に実体を生成するとき，
     * 今日から新しい曜日で作られる．
     * 実体の日付をずらす方法は採らない．ずらした先が今日より前になることや，
     * 今日より前に残した実体と同じ日になって UNIQUE (recurring_event_id, date) に当たることがあるため．
     *
     * <p>定義の書き換えを最後に行う．返す定義に，戻した後の生成済みの印が入るようにするため．
     * 一連の書き込みを1つのトランザクションで行う．途中で失敗したときは全部を取り消し，
     * 実体だけが新しい内容になって定義が古いまま残る状態を作らない．
     *
     * @return 書き換えた後の定義
     * @throws EventNotFoundException 指定した ID の定義が無いとき
     */
    @Transactional
    public RecurringEvent update(long userId, long id, RecurringEventRequest request) {
        RecurringEvent current = recurringEventRepository.findById(userId, id)
                .orElseThrow(() -> new EventNotFoundException(id));
        // 実体の書き込みと印の書き込みが別々に今日を取ると，日付が変わる瞬間に，
        // 今日の実体を消したのに起点が明日になり，今日の分が作られないことがある
        LocalDate today = appClock.today();
        if (current.dayOfWeek() == request.dayOfWeek()) {
            fixedEventRepository.updateGeneratedFrom(userId, id, today, request);
        } else {
            fixedEventRepository.deleteGeneratedFrom(userId, id, today);
            recurringEventRepository.rewindGeneratedUntil(id, today.minusDays(1));
        }
        // 直前に読めているので，ここで空になることは通常無い．読んでから書くまでの間に消された場合に備える
        return recurringEventRepository.update(userId, id, request)
                .orElseThrow(() -> new EventNotFoundException(id));
    }

    /**
     * start 以降で，曜日が dayOfWeek に一致する最初の日を返す．start 自身が一致すれば start．
     *
     * @param dayOfWeek 0:日曜 〜 6:土曜
     */
    private static LocalDate firstOccurrence(LocalDate start, int dayOfWeek) {
        // Java の DayOfWeek は 1:月曜 〜 7:日曜．7 で割った余りを取ると，日曜だけが 0 になり DB の値と揃う
        int startDayOfWeek = start.getDayOfWeek().getValue() % 7;
        // 負にならないよう 7 を足してから余りを取る（例：start が金曜 5，目的が火曜 2 → 4 日後）
        int daysAhead = (dayOfWeek - startDayOfWeek + 7) % 7;
        return start.plusDays(daysAhead);
    }
}
