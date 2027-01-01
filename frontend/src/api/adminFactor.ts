type Challenge = { stage: 'setup' | 'enroll' | 'code'; ticket: string; secret?: string; recovery?: string }

function promptFactor(step: Challenge): Promise<string> {
  return new Promise((resolve, reject) => {
    const dialog = document.createElement('dialog')
    dialog.style.cssText = 'margin:auto;padding:26px;border:1px solid #cad9d4;border-radius:20px;width:min(92vw,430px);color:#113c37;background:white;box-shadow:0 10px 70px #11292444;overflow-wrap:anywhere'
    const form = document.createElement('form')
    form.style.cssText = 'display:grid;gap:16px;font:16px/1.45 system-ui'
    const heading = document.createElement('h2')
    heading.textContent = 'SocietyCart administrator verification'
    heading.style.cssText = 'font-size:21px;font-weight:700;line-height:1.25'
    dialog.setAttribute('aria-label', heading.textContent)
    const details = document.createElement('p')
    details.textContent = step.stage === 'setup'
      ? 'Enter ADMIN_MFA_SETUP_CODE from this service’s Render environment to set up your authenticator.'
      : step.stage === 'enroll'
        ? 'Add SocietyCart in your authenticator using this time-based setup key. Save the separate recovery code offline before continuing.'
        : 'Use your authenticator code or your saved one-time recovery code.'
    form.append(heading, details)
    if (step.stage === 'enroll') {
      for (const [label, value] of [['Setup key', step.secret], ['Recovery code', step.recovery]]) {
        const item = document.createElement('div')
        const code = document.createElement('code')
        code.textContent = value ?? ''
        code.style.cssText = 'display:block;user-select:all;padding:8px;background:#eaf6f1;font-size:14px'
        item.append(label ?? '',code)
        form.append(item)
      }
    }
    const label = document.createElement('label')
    label.textContent = step.stage === 'setup' ? 'Render setup code' : 'Verification code'
    const input = document.createElement('input')
    input.style.cssText = 'width:100%;box-sizing:border-box;background:white;color:#123;padding:12px;border-radius:9px;border:1px solid #557672;margin-top:4px'
    input.type = step.stage === 'enroll' ? 'text' : 'password'
    input.autocomplete = 'off'
    input.required = true
    input.maxLength = 100
    input.autofocus = true
    label.append(input)
    const submit = document.createElement('button')
    submit.textContent = 'Continue'
    submit.type = 'submit'
    submit.style.cssText = 'border-radius:10px;background:#00675d;color:white;padding:12px;font-weight:600;cursor:pointer'
    const cancel = document.createElement('button')
    cancel.type = 'button'
    cancel.textContent = 'Cancel'
    cancel.onclick = () => dialog.close()
    dialog.onclose = () => { dialog.remove(); reject(new Error('Verification cancelled. Sign in again.')) }
    form.onsubmit = event => {
      event.preventDefault()
      resolve(input.value.trim())
      dialog.close()
    }
    form.append(label,submit,cancel)
    dialog.append(form)
    document.body.append(dialog)
    dialog.showModal()
  })
}

export async function withAdminFactor<T extends object>(
  post: (headers: Record<string,string>) => Promise<{ data: T | Challenge }>,
): Promise<T> {
  let { data } = await post({})
  while ('stage' in data && 'ticket' in data) {
    const step = data as Challenge
    const answer = await promptFactor(step)
    data = (await post({ 'X-MFA-Ticket': step.ticket, 'X-MFA-Answer': answer })).data
  }
  return data as T
}
