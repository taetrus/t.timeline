import { useNow } from '../hooks/useNow';
import { formatClock } from '../timeFormat';
import './Clock.css';

const DATE = new Intl.DateTimeFormat('en-GB', { weekday: 'short', day: 'numeric', month: 'short' });

const Clock = () => {
  const now = useNow(1000);
  return (
    <div className="clock">
      <time className="clock-time data" dateTime={new Date(now).toISOString()}>
        {formatClock(now)}
      </time>
      <span className="clock-date">{DATE.format(new Date(now))}</span>
    </div>
  );
};

export default Clock;
