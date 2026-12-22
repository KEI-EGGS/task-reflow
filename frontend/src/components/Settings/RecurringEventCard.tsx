import type { RecurringEvent } from '../../api/recurringEvents'
import './RecurringEventCard.css'

type Props = {
  event: RecurringEvent
  /** × が押されたとき．この予定を渡す */
  onDelete: (event: RecurringEvent) => void
}

/**
 * 毎週の予定1件のカード．予定名と時刻を出す．
 * × は押されたことを知らせるだけで，確認と削除は親が受け持つ
 */
function RecurringEventCard({ event, onDelete }: Props) {
  return (
    <div className="recurring-event-card">
      <div className="recurring-event-card-body">
        <span className="recurring-event-card-title">↻ {event.title}</span>
        <span className="recurring-event-card-time">
          {event.startTime}〜{event.endTime}
        </span>
      </div>
      <button
        type="button"
        className="recurring-event-card-delete"
        // 見えている文字は × だけなので，読み上げには何をするボタンかを伝える
        aria-label={`「${event.title}」を削除`}
        onClick={() => onDelete(event)}
      >
        ×
      </button>
    </div>
  )
}

export default RecurringEventCard
