import { DAY_MINUTES, hourLines, minutesToPx } from '../../functions/timeGrid'

/** 1日ぶんの時間軸．0:00〜24:00 の高さを持つ箱に，1時間ごとの横線を引く */
function TimeGrid() {
  return (
    <div className="time-grid" style={{ height: minutesToPx(DAY_MINUTES) }}>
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
