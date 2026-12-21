/** 月曜はじまりの1週間．日付は API に渡せる yyyy-MM-dd 文字列で持つ */
export type Week = {
  /** 月曜から日曜までの7日 */
  days: string[]
  /** 期間の開始 ＝ days[0] */
  from: string
  /** 期間の終了 ＝ days[6] */
  to: string
}

/**
 * Date を yyyy-MM-dd にする．
 * toISOString() は UTC に変換するので，JST では9時間ぶん前日にずれる．ローカルの値から組み立てる．
 */
export function toISODate(d: Date): string {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

/**
 * yyyy-MM-dd をローカル日付の Date にする．toISODate の逆．
 * new Date(文字列) は UTC 0 時になり，タイムゾーンによって前日にずれるので使わない
 */
export function fromISODate(s: string): Date {
  const [y, m, d] = s.split('-').map(Number)
  return new Date(y, m - 1, d)
}

/** d の n 日後（n が負なら前）を返す．元の Date は書き換えない */
export function shiftDays(d: Date, n: number): Date {
  const shifted = new Date(d)
  // setDate は月末を超える値を繰り上げるので，月またぎ・年またぎを自分で扱わなくてよい
  shifted.setDate(d.getDate() + n)
  return shifted
}

/** 指定した日を含む週（月曜はじまり）を返す */
export function weekOf(date: Date): Week {
  // getDay() は 0:日曜 〜 6:土曜．月曜を 0 にするため 6 を足して 7 で割った余りを取る
  const offsetFromMonday = (date.getDay() + 6) % 7
  const monday = new Date(date)
  monday.setDate(date.getDate() - offsetFromMonday)

  const days = Array.from({ length: 7 }, (_, i) => {
    const d = new Date(monday)
    // setDate は月末を超える値を繰り上げるので，月またぎ・年またぎを自分で扱わなくてよい
    d.setDate(monday.getDate() + i)
    return toISODate(d)
  })
  return { days, from: days[0], to: days[6] }
}

/** 曜日の名前．画面上の順番（0:月曜 〜 6:日曜）で並べる */
export const WEEKDAY_LABELS = ['月', '火', '水', '木', '金', '土', '日']

/**
 * 画面上の順番（0:月曜 〜 6:日曜）を，曜日の番号（0:日曜 〜 6:土曜）にする．
 * 曜日の番号は DB・API・Date.getDay() で共通．画面の列だけが月曜はじまりで並ぶので，順番と番号がずれる
 */
export function toDbDayOfWeek(dayIndex: number): number {
  return (dayIndex + 1) % 7
}

/** 曜日の番号（0:日曜 〜 6:土曜）を，画面上の順番（0:月曜 〜 6:日曜）にする．toDbDayOfWeek の逆 */
export function fromDbDayOfWeek(dow: number): number {
  return (dow + 6) % 7
}
