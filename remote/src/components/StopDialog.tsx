import { Square } from 'lucide-react';
import { useEffect, useRef } from 'react';

interface StopDialogProps {
  onCancel: () => void;
  onConfirm: () => void;
}

export function StopDialog({ onCancel, onConfirm }: StopDialogProps) {
  const cancelRef = useRef<HTMLButtonElement>(null);
  const dialogRef = useRef<HTMLElement>(null);

  useEffect(() => {
    const previousFocus = document.activeElement instanceof HTMLElement ? document.activeElement : null;
    cancelRef.current?.focus();
    function onKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        event.preventDefault();
        onCancel();
        return;
      }
      if (event.key !== 'Tab') return;
      const buttons = dialogRef.current?.querySelectorAll<HTMLButtonElement>('button');
      if (!buttons?.length) return;
      const first = buttons[0];
      const last = buttons[buttons.length - 1];
      if (event.shiftKey && document.activeElement === first) {
        event.preventDefault();
        last.focus();
      } else if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault();
        first.focus();
      }
    }
    document.addEventListener('keydown', onKeyDown);
    return () => {
      document.removeEventListener('keydown', onKeyDown);
      previousFocus?.focus();
    };
  }, [onCancel]);

  return (
    <div className="dialog-backdrop">
      <section
        ref={dialogRef}
        className="confirm-dialog"
        role="alertdialog"
        aria-modal="true"
        aria-labelledby="stop-title"
        aria-describedby="stop-description"
      >
        <span className="dialog-icon" aria-hidden="true"><Square size={25} /></span>
        <h2 id="stop-title">Stop navigation?</h2>
        <p id="stop-description">This clears the current route and returns the Realme to free-drive mode.</p>
        <div className="dialog-actions">
          <button ref={cancelRef} type="button" className="secondary-button" onClick={onCancel}>Keep navigating</button>
          <button type="button" className="danger-button" onClick={onConfirm}>Stop navigation</button>
        </div>
      </section>
    </div>
  );
}
