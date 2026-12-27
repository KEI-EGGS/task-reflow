import type { FixedEvent } from '../../api/fixedEvents'
import { minutesToPx, parseHHmm, type Lane } from '../../functions/timeGrid'
import RepeatIcon from '../Common/RepeatIcon'
import './EventBlock.css'

type Props = {
  event: FixedEvent
  /** 同じ日の予定と重ならないように決めた，横方向の置き場所 */
  lane: Lane
  /** ブロックが押されたとき．この予定を渡す */
  onSelect: (event: FixedEvent) => void
}

/**
 * 固定イベント1件を，時間軸の上に四角で描く．
 * 縦の位置と高さは開始・終了の時刻から，横の位置と幅は lane から決める
 */
function EventBlock({ event, lane, onSelect }: Props) {
  const start = parseHHmm(event.startTime)
  const end = parseHHmm(event.endTime)
  // 繰り返しから作られた予定は，単発の予定と見分けが付くようにする
  const isRecurring = event.recurringEventId !== null

  return (
    <div
      className={isRecurring ? 'event-block recurring' : 'event-block'}
      style={{
        top: minutesToPx(start),
        height: minutesToPx(end - start),
        // 時間軸の幅を lanes 等分し，左から lane 番目に置く
        left: `${(lane.lane / lane.lanes) * 100}%`,
        width: `${100 / lane.lanes}%`,
      }}
      onClick={(e) => {
        // ブロックの上のクリックは，下にある時間軸のクリックとして扱わない
        e.stopPropagation()
        onSelect(event)
      }}
    >
      <span className="event-title">
        {isRecurring && <RepeatIcon />}
        {event.title}
      </span>
      <span className="event-time">
        {event.startTime}〜{event.endTime}
      </span>
    </div>
  )
}

export default EventBlock
