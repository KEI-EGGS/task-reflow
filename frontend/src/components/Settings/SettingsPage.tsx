import WorkHoursEditor from './WorkHoursEditor'
import './SettingsPage.css'

type Props = {
  /** 「戻る」が押されたとき */
  onBack: () => void
}

/** 設定画面．見出しと戻るボタンを出し，その下に設定の項目を並べる */
function SettingsPage({ onBack }: Props) {
  return (
    <div className="settings">
      <header className="settings-nav">
        <button onClick={onBack}>← 戻る</button>
        <h1>設定</h1>
      </header>

      <section>
        <h2>稼働時間</h2>
        <WorkHoursEditor />
      </section>
    </div>
  )
}

export default SettingsPage
