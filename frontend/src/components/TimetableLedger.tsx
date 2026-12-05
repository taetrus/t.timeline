import { useEffect, useMemo, useRef } from 'react';
import { EM, SM, CM, Selection } from '../types';
import { endMs, startMs, phaseOf, emPhase, Phase, formatClock, formatDuration } from '../timeFormat';
import { useNow } from '../hooks/useNow';
import './TimetableLedger.css';

interface TimetableLedgerProps {
  ems: EM[];
  selection: Selection;
  onSelect: (selection: Selection) => void;
}

/** Finds the EM that owns the selection; with none, the latest running EM, else the latest EM. */
const PHASE_LABEL: Record<Phase, string> = { running: 'Running', scheduled: 'Scheduled', done: 'Completed' };

const resolveEM = (ems: EM[], selection: Selection, now: number): EM | undefined => {
  if (selection) {
    for (const em of ems) {
      if (selection.kind === 'em' && em.id === selection.id) return em;
      if (selection.kind === 'sm' && em.sms.some((s) => s.id === selection.id)) return em;
      if (selection.kind === 'cm' && em.sms.some((s) => s.cms.some((c) => c.id === selection.id))) return em;
    }
  }
  const running = ems.filter((em) => emPhase(em, now) === 'running');
  const pool = running.length > 0 ? running : ems;
  // Live EMs may have no start time of their own; their first SM starts the service
  const departs = (em: EM) => (em.sms.length > 0 ? startMs(em.sms[0].startTime) : startMs(em.startTime)) || 0;
  return [...pool].sort((a, b) => departs(b) - departs(a))[0];
};

const TimetableLedger = ({ ems, selection, onSelect }: TimetableLedgerProps) => {
  const now = useNow(1000);
  // Re-resolve once a second too, so the default EM follows the running service
  const nowSecond = Math.floor(now / 1000);
  const em = useMemo(() => resolveEM(ems, selection, nowSecond * 1000), [ems, selection, nowSecond]);

  // Rows created after the first render (live feed or AI) arrive with a short flash.
  // Track every EM so switching the ledger to another EM does not flash its rows.
  const seen = useRef<Set<string> | null>(null);
  const keys = ems.flatMap((x) => x.sms.flatMap((s) => [`sm${s.id}`, ...s.cms.map((c) => `cm${c.id}`)]));
  const fresh = new Set(seen.current ? keys.filter((k) => !seen.current!.has(k)) : []);
  useEffect(() => {
    seen.current = new Set([...(seen.current ?? []), ...keys]);
  });

  if (!em) {
    return (
      <aside className="ledger" id="timetable" tabIndex={-1} aria-label="Timetable">
        <div className="ledger-empty">
          <h2 className="ledger-title">Timetable</h2>
          <p>Select an EM on the timeline to see its stops and times.</p>
        </div>
      </aside>
    );
  }

  const emStart = em.sms.length > 0 ? startMs(em.sms[0].startTime) : startMs(em.startTime);
  const phase = emPhase(em, now);
  const emRunning = phase === 'running';
  const emEnd = emRunning ? now : em.sms.reduce((m, s) => Math.max(m, endMs(s.endTime, now)), emStart);
  const cmTotal = em.sms.reduce((n, s) => n + s.cms.length, 0);

  const selectedItem = (() => {
    if (!selection || selection.kind === 'em') return null;
    for (const sm of em.sms) {
      if (selection.kind === 'sm' && sm.id === selection.id) return { kind: 'sm' as const, sm };
      const cm = sm.cms.find((c) => c.id === selection.id);
      if (selection.kind === 'cm' && cm) return { kind: 'cm' as const, sm, cm };
    }
    return null;
  })();

  const isSel = (kind: 'sm' | 'cm', id: number) => selection?.kind === kind && selection.id === id;

  const row = (kind: 'sm' | 'cm', item: SM | CM, parent?: SM) => {
    const s = startMs(item.startTime);
    const itemPhase = phaseOf(item.startTime, item.endTime, now);
    const e = endMs(item.endTime, now);
    const overrun = parent && parent.endTime && item.endTime ? e - endMs(parent.endTime, now) : 0;
    const key = `${kind}${item.id}`;
    return (
      <tr
        key={key}
        className={`ledger-row ledger-${kind} is-${itemPhase}${isSel(kind, item.id) ? ' is-selected' : ''}${fresh.has(key) ? ' is-fresh' : ''}`}
        onClick={() => onSelect({ kind, id: item.id })}
      >
        <th scope="row">
          <button
            type="button"
            className="ledger-stop"
            aria-pressed={isSel(kind, item.id)}
            onClick={(ev) => {
              ev.stopPropagation();
              onSelect({ kind, id: item.id });
            }}
          >
            {item.name}
          </button>
          {overrun > 0 && <span className="ledger-overrun">+{formatDuration(overrun)} past {parent!.name}</span>}
        </th>
        <td className="data">{formatClock(s)}</td>
        {/* A running stop has not departed: DEP stays blank (planned time in the tooltip), DUR counts up */}
        <td className="data" title={itemPhase === 'running' && item.endTime ? `Planned ${formatClock(e)}` : undefined}>
          {itemPhase === 'running' ? '—' : item.endTime ? formatClock(e) : '—'}
        </td>
        <td className="data">
          {itemPhase === 'running' ? (
            <>
              {formatDuration(now - s)}
              {item.endTime && <span className="ledger-planned">/{formatDuration(e - s)}</span>}
            </>
          ) : (
            formatDuration(e - s)
          )}
        </td>
      </tr>
    );
  };

  return (
    <aside className="ledger" id="timetable" tabIndex={-1} aria-label={`Timetable for ${em.name}`}>
      <header className="ledger-head">
        <div className="ledger-title-row">
          <h2 className="ledger-title">{em.name}</h2>
          <span className={`ledger-status is-${phase}`}>{PHASE_LABEL[phase]}</span>
          <label className="ledger-switch">
            <span className="visually-hidden">Show EM</span>
            <select value={em.id} onChange={(e) => onSelect({ kind: 'em', id: Number(e.target.value) })}>
              {ems.map((x) => (
                <option key={x.id} value={x.id}>
                  {x.name}
                </option>
              ))}
            </select>
          </label>
        </div>
        <dl className="ledger-meta">
          <div>
            <dt>{phase === 'scheduled' ? 'Departs' : 'Departed'}</dt>
            <dd className="data">{Number.isNaN(emStart) ? '—' : formatClock(emStart)}</dd>
          </div>
          <div>
            <dt>{emRunning ? 'Elapsed' : phase === 'scheduled' ? 'Due in' : 'Duration'}</dt>
            <dd className="data">
              {Number.isNaN(emStart) ? '—' : formatDuration(phase === 'scheduled' ? emStart - now : emEnd - emStart)}
            </dd>
          </div>
          <div>
            <dt>Stops</dt>
            <dd className="data">
              {em.sms.length} SM · {cmTotal} CM
            </dd>
          </div>
        </dl>
      </header>

      <div className="ledger-scroll">
        {em.sms.length === 0 ? (
          <p className="ledger-note">{em.name} has no SMs yet.</p>
        ) : (
          <table className="ledger-table">
            <thead>
              <tr>
                <th scope="col">Stop</th>
                <th scope="col">Arr</th>
                <th scope="col">Dep</th>
                <th scope="col">Dur</th>
              </tr>
            </thead>
            <tbody>{em.sms.flatMap((sm) => [row('sm', sm), ...sm.cms.map((cm) => row('cm', cm, sm))])}</tbody>
          </table>
        )}

        {selectedItem && (
          <section className="ledger-detail" aria-label="Selected item">
            <h3>
              {selectedItem.kind === 'sm' ? selectedItem.sm.name : selectedItem.cm.name}
              <span className="ledger-detail-path">
                {em.name}
                {selectedItem.kind === 'cm' ? ` › ${selectedItem.sm.name}` : ''}
              </span>
            </h3>
            {(() => {
              const item = selectedItem.kind === 'sm' ? selectedItem.sm : selectedItem.cm;
              const s = startMs(item.startTime);
              const e = endMs(item.endTime, now);
              const itemPhase = phaseOf(item.startTime, item.endTime, now);
              const parentEnd = selectedItem.kind === 'cm' && selectedItem.sm.endTime && item.endTime
                ? endMs(selectedItem.sm.endTime, now)
                : null;
              return (
                <dl className="ledger-detail-grid">
                  <div><dt>Start</dt><dd className="data">{formatClock(s)}</dd></div>
                  <div><dt>{itemPhase === 'done' ? 'End' : 'Planned end'}</dt><dd className="data">{item.endTime ? formatClock(e) : 'open'}</dd></div>
                  <div><dt>Status</dt><dd>{PHASE_LABEL[itemPhase]}</dd></div>
                  <div>
                    <dt>{itemPhase === 'running' ? 'Elapsed' : 'Duration'}</dt>
                    <dd className="data">{formatDuration(itemPhase === 'running' ? now - s : e - s)}</dd>
                  </div>
                  <div><dt>ID</dt><dd className="data">{item.id}</dd></div>
                  {selectedItem.kind === 'sm' && (
                    <div><dt>CMs</dt><dd className="data">{selectedItem.sm.cms.length}</dd></div>
                  )}
                  {parentEnd !== null && e > parentEnd && (
                    <div className="ledger-detail-wide">
                      <dt>Past {selectedItem.sm.name} end</dt>
                      <dd className="data">+{formatDuration(e - parentEnd)} (allowed)</dd>
                    </div>
                  )}
                </dl>
              );
            })()}
          </section>
        )}
      </div>
    </aside>
  );
};

export default TimetableLedger;
