import {
  DAY_MINUTES,
  formatHHmm,
  hourLines,
  minutesToPx,
} from '../../functions/timeGrid'
import './TimeAxis.css'

/**
 * 時間軸の左端に置く時刻のラベル．
 * 位置は TimeGrid の横線と同じ計算で出す．別々に計算すると，線とラベルの高さがずれうる
 */
function TimeAxis() {
  return (
    <div className="time-axis" style={{ height: minutesToPx(DAY_MINUTES) }}>
      {hourLines().map((min) => (
        <span
          key={min}
          className="hour-label"
          style={{ top: minutesToPx(min) }}
        >
          {formatHHmm(min)}
        </span>
      ))}
    </div>
  )
}

export default TimeAxis
