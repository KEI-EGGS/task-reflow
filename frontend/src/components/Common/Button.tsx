import type { ComponentProps } from 'react'
import './Button.css'

type Props = ComponentProps<'button'> & {
  /** 形の種類．省略すると default */
  variant?: 'default' | 'primary' | 'danger'
}

/**
 * 文字の入ったボタン．形を3種類から選ぶ．
 * default は白い面と細い枠，primary は先へ進む操作（追加・保存），danger は取り消せない操作（削除）．
 * 種類のほかは，<button> と同じ属性をそのまま受け取る
 */
function Button({
  variant = 'default',
  type = 'button',
  className,
  ...rest
}: Props) {
  // 呼ぶ側の className は後ろに足す．並びの中での置き場所（左端に寄せるなど）を，呼ぶ側が決められるようにする
  const classes = ['button', `button-${variant}`, className]
    .filter(Boolean)
    .join(' ')
  return <button type={type} className={classes} {...rest} />
}

export default Button
