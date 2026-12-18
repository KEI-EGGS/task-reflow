import type { WorkHours } from '../../api/workHours'
import {
  DAY_MINUTES,
  hourLines,
  minutesToPx,
  parseHHmm,
} from '../../functions/timeGrid'

type Props = {
  /** この曜日の稼働時間．未設定の曜日なら undefined */
  workHours: WorkHours | undefined
}

/**
 * 1日ぶんの時間軸．0:00〜24:00 の高さを持つ箱に，1時間ごとの横線を引く．
 * 稼働時間があれば，その時間帯を明るい帯にする
 */
function TimeGrid({ workHours }: Props) {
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
    </div>
  )
}

export default TimeGrid
