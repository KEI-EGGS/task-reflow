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
  /** 現在時刻（0:00 からの分）．今日の列にだけ渡され，それ以外は undefined */
  nowMinutes: number | undefined
}

/**
 * 1日ぶんの時間軸．0:00〜24:00 の高さを持つ箱に，1時間ごとの横線を引く．
 * 稼働時間があれば，その時間帯を明るい帯にする．今日の列には現在時刻の線も引く
 */
function TimeGrid({ workHours, nowMinutes }: Props) {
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
      {/* 0:00 ちょうどは 0 で，そのまま条件にすると線が出ない．undefined かどうかで見る */}
      {nowMinutes !== undefined && (
        <div className="now-line" style={{ top: minutesToPx(nowMinutes) }} />
      )}
    </div>
  )
}

export default TimeGrid
