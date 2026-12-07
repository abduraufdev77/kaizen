import { useState } from 'react';
import { __ } from '../../lib/i18n';
import { Dialog } from '../../ui/Dialog';
import { tokenStore } from '../../lib/http';
import { useToast } from '../../ui/Toast';
import { identityApi } from './api';

const MIN_LENGTH = 8;
const EMPTY = { currentPassword: '', newPassword: '', confirmPassword: '' };

export function ChangePasswordDialog({ onClose }: { onClose: () => void }) {
  const toast = useToast();
  const [form, setForm] = useState(EMPTY);
  const [saving, setSaving] = useState(false);
  const mismatch = form.confirmPassword !== '' && form.confirmPassword !== form.newPassword;

  const submit = async () => {
    if (form.newPassword !== form.confirmPassword) return;
    setSaving(true);
    const ok = await toast.run(
      // The old token stops working once the password changes; keep this session on the new one.
      () => identityApi.changePassword(form.currentPassword, form.newPassword).then((result) => tokenStore.set(result.token)),
      __('Password changed.'),
    );
    setSaving(false);
    if (ok) onClose();
  };

  return (
    <Dialog title={__('Change password')} onClose={onClose} onSubmit={submit} submitLabel={__('Change password')} submitDisabled={saving || mismatch}>
      <div>
        <label className="label" htmlFor="cp-current">{__('Current password')}</label>
        <input id="cp-current" type="password" className="input" value={form.currentPassword} onChange={(e) => setForm({ ...form, currentPassword: e.target.value })} autoComplete="current-password" required autoFocus />
      </div>
      <div>
        <label className="label" htmlFor="cp-new">{__('New password (min 8)')}</label>
        <input id="cp-new" type="password" className="input" value={form.newPassword} onChange={(e) => setForm({ ...form, newPassword: e.target.value })} minLength={MIN_LENGTH} autoComplete="new-password" required />
      </div>
      <div>
        <label className="label" htmlFor="cp-confirm">{__('Confirm new password')}</label>
        <input id="cp-confirm" type="password" className="input" value={form.confirmPassword} onChange={(e) => setForm({ ...form, confirmPassword: e.target.value })} minLength={MIN_LENGTH} autoComplete="new-password" required aria-invalid={mismatch} aria-describedby={mismatch ? 'cp-mismatch' : undefined} />
        {mismatch && <p id="cp-mismatch" className="mt-1 text-sm text-red-600">{__('The new passwords do not match.')}</p>}
      </div>
    </Dialog>
  );
}
