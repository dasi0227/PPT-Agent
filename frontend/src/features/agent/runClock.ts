export interface RunClock {
  elapsedMs: number;
  runningSince: number;
}

export function runElapsed(clock: RunClock, now: number): number {
  return clock.elapsedMs + (clock.runningSince === 0 ? 0 : Math.max(0, now - clock.runningSince));
}
