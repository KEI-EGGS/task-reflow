import './WorkHoursDay.css'

/** 1曜日ぶんの入力の内容 */
export type WorkHoursInput = {
  /** 作業する日か．false なら，稼働時間は未設定として扱う */
  enabled: boolean
  /** 開始と終了．HH:mm．enabled が false の間も，入れ直したときのために残しておく */
  startTime: string
  endTime: string
}

/** 「作業する」を入れたときに時刻が空なら入れる値 */
const DEFAULT_START_TIME = '09:00'
const DEFAULT_END_TIME = '22:00'

type Props = {
  /** 列の頭に出す曜日の名前 */
  label: string
  value: WorkHoursInput
  /** この曜日の保存に失敗したときのメッセージ．無ければ undefined */
  error: string | undefined
  /** true の間は入力できない．保存の通信中に使う */
  disabled: boolean
  /** 入力が変わったとき．変わった後の内容を渡す */
  onChange: (value: WorkHoursInput) => void
}

/**
 * 1つの曜日の稼働時間を入力する列．値は親が持ち，ここは表示と，変わったことの通知だけを受け持つ
 */
function WorkHoursDay({ label, value, error, disabled, onChange }: Props) {
  /** 「作業する」の付け外し．入れたときに時刻が空なら，既定の時刻を入れる */
  function handleToggle(enabled: boolean) {
    onChange({
      enabled,
      startTime: value.startTime || DEFAULT_START_TIME,
      endTime: value.endTime || DEFAULT_END_TIME,
    })
  }

  return (
    <div className="work-hours-day">
      <span className="work-hours-day-label">{label}</span>
      <label className="work-hours-day-toggle">
        <input
          type="checkbox"
          checked={value.enabled}
          disabled={disabled}
          onChange={(e) => handleToggle(e.target.checked)}
        />
        作業する
      </label>
      <input
        type="time"
        step="1800"
        aria-label={`${label}曜の開始`}
        value={value.startTime}
        disabled={disabled || !value.enabled}
        onChange={(e) => onChange({ ...value, startTime: e.target.value })}
      />
      <span className="work-hours-day-tilde">〜</span>
      <input
        type="time"
        step="1800"
        aria-label={`${label}曜の終了`}
        value={value.endTime}
        disabled={disabled || !value.enabled}
        onChange={(e) => onChange({ ...value, endTime: e.target.value })}
      />
      {error && <p className="error">{error}</p>}
    </div>
  )
}

export default WorkHoursDay
