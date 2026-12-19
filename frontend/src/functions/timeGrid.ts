// 時間軸グリッドの計算．時刻は「0:00 からの経過分」に直して扱う．
// 値を受け取って値を返す関数だけを置き，React には依存させない

import type { FixedEvent } from '../api/fixedEvents'
import type { WorkHours } from '../api/workHours'

/** 1時間ぶんの高さ（px）．横線の間隔はこの値で決まる */
export const HOUR_PX = 48

/** 横線を引く間隔（分） */
export const LINE_MINUTES = 60

/** クリックした位置の時刻を丸める刻み（分） */
export const SNAP_MINUTES = 30

/** 1日の長さ（分）．グリッドは常に 0:00 からこの時刻（24:00）までを描く */
export const DAY_MINUTES = 24 * 60

/** 稼働時間がどの曜日にも無いとき，画面を開いて最初に上端へ合わせる時刻（8:00） */
const DEFAULT_SCROLL_MINUTES = 8 * 60

/** 最も早い稼働時間の開始より，どれだけ前を上端にするか（分） */
const SCROLL_MARGIN_MINUTES = 60

/** "HH:mm" を 0:00 からの経過分にする．"09:30" → 570 */
export function parseHHmm(s: string): number {
  const [h, m] = s.split(':').map(Number)
  return h * 60 + m
}

/**
 * 0:00 からの経過分を "HH:mm" にする．570 → "09:30"．
 * 1440 は "24:00" になる（"00:00" には折り返さない）
 */
export function formatHHmm(min: number): string {
  const h = String(Math.floor(min / 60)).padStart(2, '0')
  const m = String(min % 60).padStart(2, '0')
  return `${h}:${m}`
}

/** 分を step の倍数に切り捨てる．575 → 570（step が 30 のとき） */
export function snapDown(min: number, step = SNAP_MINUTES): number {
  return Math.floor(min / step) * step
}

/** 0:00 からの経過分を，グリッドの上端からの距離（px）にする．570 → 456 */
export function minutesToPx(min: number): number {
  return (min / 60) * HOUR_PX
}

/** グリッドの上端からの距離（px）を，0:00 からの経過分にする．minutesToPx の逆 */
export function pxToMinutes(px: number): number {
  return (px / HOUR_PX) * 60
}

/** 横線を引く位置を，0:00 からの経過分で返す．0, 60, …, 1380 の 24 本 */
export function hourLines(): number[] {
  const lines: number[] = []
  for (let min = 0; min < DAY_MINUTES; min += LINE_MINUTES) {
    lines.push(min)
  }
  return lines
}

/** その日時が，0:00 から何分たった時刻かを返す．10:30 → 630 */
export function minutesOfDay(date: Date): number {
  return date.getHours() * 60 + date.getMinutes()
}

/**
 * 画面を開いたとき，グリッドの上端に合わせる時刻を返す．
 * 最も早い稼働時間の開始の少し前にして，1日の始まりが画面の上に来るようにする．
 * 稼働時間がどの曜日にも無ければ 8:00
 */
export function initialScrollMinutes(hours: WorkHours[]): number {
  if (hours.length === 0) {
    return DEFAULT_SCROLL_MINUTES
  }
  const earliest = Math.min(...hours.map((h) => parseHHmm(h.startTime)))
  // 開始が 0:30 のように早いとき，0:00 より前（負の値）にしない
  return Math.max(0, earliest - SCROLL_MARGIN_MINUTES)
}

/** 重なる予定を横に並べるときの，1件ぶんの置き場所 */
export type Lane = {
  /** 左から何番目の列か（0 はじまり） */
  lane: number
  /**
   * 時間帯が重なってつながっている予定の塊の中での，列の総数．
   * 予定の幅は，グリッドの幅をこの数で等分したものになる
   */
  lanes: number
}

/**
 * 同じ日の予定を，時間帯が重なるものどうしが別の列になるよう振り分ける．
 * 開始の早い順に見て，空いている列のうち一番左に入れる．どの列も塞がっていれば列を増やす．
 * 終了と開始が同じ時刻（10:00 終わりと 10:00 始まり）は，重なりと見なさない．
 * 列の総数は，重なってつながっている予定の塊ごとに数える．
 * 1日全体で数えると，どれとも重ならない予定まで細くなるため
 *
 * @param events 同じ日の予定．並び順は問わない
 * @returns 予定の id → 置き場所
 */
export function assignLanes(events: FixedEvent[]): Map<number, Lane> {
  const sorted = [...events].sort(
    (a, b) => parseHHmm(a.startTime) - parseHHmm(b.startTime),
  )
  const result = new Map<number, Lane>()
  // 以下の3つは，いま見ている塊のぶん．塊が切れるたびに空に戻す
  // 各列に最後に入れた予定の終了時刻（分）．添字が列の番号
  let laneEnds: number[] = []
  let laneOfEvent = new Map<number, number>()
  // 塊の中で一番遅い終了時刻（分）
  let groupEnd = 0

  /** いま見ている塊を締める．塊の予定に列の総数を付けて結果へ移す */
  function closeGroup() {
    for (const [id, lane] of laneOfEvent) {
      result.set(id, { lane, lanes: laneEnds.length })
    }
    laneEnds = []
    laneOfEvent = new Map()
  }

  for (const event of sorted) {
    const start = parseHHmm(event.startTime)
    const end = parseHHmm(event.endTime)
    // 塊のどの予定よりも後に始まるなら，ここで塊が切れる
    if (start >= groupEnd) {
      closeGroup()
    }
    // 前の予定がもう終わっている列を，左から探す
    let lane = laneEnds.findIndex((laneEnd) => laneEnd <= start)
    if (lane === -1) {
      lane = laneEnds.length
    }
    laneEnds[lane] = end
    laneOfEvent.set(event.id, lane)
    groupEnd = Math.max(groupEnd, end)
  }
  // 最後の塊は，ループの中では締められない
  closeGroup()
  return result
}
