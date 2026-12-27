import type { RecurringEvent } from '../../api/recurringEvents'
import RepeatIcon from '../Common/RepeatIcon'
import './RecurringEventCard.css'

type Props = {
  event: RecurringEvent
  /** カードが押されたとき．この予定を渡す */
  onSelect: (event: RecurringEvent) => void
}

/**
 * 毎週の予定1件のカード．予定名と時刻を出す．
 * 押されたことを知らせるだけで，押した後に何を開くかは親が受け持つ
 */
function RecurringEventCard({ event, onSelect }: Props) {
  return (
    // 押せる要素なので button にする．div に onClick を付ける形だと，キーボードで選べない
    <button
      type="button"
      className="recurring-event-card"
      onClick={() => onSelect(event)}
    >
      <span className="recurring-event-card-title">
        <RepeatIcon />
        {event.title}
      </span>
      <span className="recurring-event-card-time">
        {event.startTime}〜{event.endTime}
      </span>
    </button>
  )
}

export default RecurringEventCard
