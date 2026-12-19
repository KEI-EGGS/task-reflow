import type { FixedEvent } from '../../api/fixedEvents'
import type { WorkHours } from '../../api/workHours'
import {
  DAY_MINUTES,
  assignLanes,
  hourLines,
  minutesToPx,
  parseHHmm,
} from '../../functions/timeGrid'
import EventBlock from './EventBlock'
import './TimeGrid.css'

type Props = {
  /** この日の固定イベント */
  events: FixedEvent[]
  /** この曜日の稼働時間．未設定の曜日なら undefined */
  workHours: WorkHours | undefined
  /** 現在時刻（0:00 からの分）．今日の列にだけ渡され，それ以外は undefined */
  nowMinutes: number | undefined
  /** 予定のブロックが押されたとき */
  onSelectEvent: (event: FixedEvent) => void
}

/**
 * 1日ぶんの時間軸．0:00〜24:00 の高さを持つ箱に，1時間ごとの横線を引く．
 * 稼働時間があれば，その時間帯を明るい帯にする．その上に固定イベントのブロックを置き，
 * 今日の列には現在時刻の線も引く
 */
function TimeGrid({ events, workHours, nowMinutes, onSelectEvent }: Props) {
  // 時間帯の重なる予定を横に並べるための，予定ごとの置き場所
  const lanes = assignLanes(events)

  return (
    <div className="time-grid" style={{ height: minutesToPx(DAY_MINUTES) }}>
      {/* 横線より先に置き，線が帯の上に描かれるようにする */}
      {workHours && (
        <div
          className="work-hours"
          style={{
            top: minutesToPx(parseHHmm(workHours.startTime)),
            height: minutesToPx(
              parseHHmm(workHours.endTime) - parseHHmm(workHours.startTime),
            ),
          }}
        />
      )}
      {hourLines().map((min) => (
        <div
          key={min}
          className="hour-line"
          style={{ top: minutesToPx(min) }}
        />
      ))}
      {/* 横線より後，現在時刻の線より前に書く．
          ブロックは横線の手前，現在時刻の線はブロックの手前になる */}
      {events.map((event) => {
        const lane = lanes.get(event.id)
        // assignLanes は渡した予定すべてに置き場所を返すので，無いことはない．型から undefined を外すための確認
        if (!lane) return null
        return (
          <EventBlock
            key={event.id}
            event={event}
            lane={lane}
            onSelect={onSelectEvent}
          />
        )
      })}
      {/* 0:00 ちょうどは 0 で，そのまま条件にすると線が出ない．undefined かどうかで見る */}
      {nowMinutes !== undefined && (
        <div className="now-line" style={{ top: minutesToPx(nowMinutes) }} />
      )}
    </div>
  )
}

export default TimeGrid
