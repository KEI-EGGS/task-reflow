import { DAY_MINUTES, formatHHmm, parseHHmm } from '../../functions/timeGrid'
import type { EventFormValues } from './EventForm'

/**
 * 追加モーダルを開くときに渡す「どこに置くか」．フォームの初期値になる．
 * startTime は予定のフォームだけが使う．時間軸の上で開いたときに入る
 */
export type Placement = { date: string; startTime?: string }

/** 置き場所に時刻が無いときの，開始時刻の初期値 */
const DEFAULT_START_TIME = '09:00'

/**
 * 終了時刻の初期値．開始の 60 分後にする．
 * 日をまたぐ予定は作れないので，24:00 以降になるときは 23:59 にする
 */
function defaultEndTime(startTime: string): string {
  const end = parseHHmm(startTime) + 60
  return end >= DAY_MINUTES ? '23:59' : formatHHmm(end)
}

/** 置き場所から，予定を追加するフォームの初期値を作る．名前と説明は空で始める */
export function toEventFormValues(placement: Placement): EventFormValues {
  const startTime = placement.startTime ?? DEFAULT_START_TIME
  return {
    date: placement.date,
    startTime,
    endTime: defaultEndTime(startTime),
    title: '',
    description: '',
  }
}
