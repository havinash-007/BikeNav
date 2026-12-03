import { CircleAlert, Info } from 'lucide-react';
import type { Feedback as FeedbackData } from '../protocol/types';

export function Feedback({ feedback }: { feedback: FeedbackData | null }) {
  if (!feedback) return <div className="sr-only" aria-live="polite" />;
  return (
    <div
      className={`feedback ${feedback.kind === 'error' ? 'feedback-error' : ''}`}
      role={feedback.kind === 'error' ? 'alert' : 'status'}
      aria-live={feedback.kind === 'error' ? 'assertive' : 'polite'}
    >
      {feedback.kind === 'error' ? <CircleAlert size={19} aria-hidden="true" /> : <Info size={19} aria-hidden="true" />}
      <span>{feedback.text}</span>
    </div>
  );
}
