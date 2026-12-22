import { Injectable, signal } from '@angular/core';

const KEY = 'carmart.compare';
export const COMPARE_MAX = 3;

/** Up to 3 listing ids to compare, kept in localStorage so the list survives reloads. */
@Injectable({ providedIn: 'root' })
export class CompareService {
  readonly ids = signal<number[]>(read());

  has(id: number): boolean {
    return this.ids().includes(id);
  }

  /** Returns false when the list is already full. */
  add(id: number): boolean {
    if (this.has(id)) return true;
    if (this.ids().length >= COMPARE_MAX) return false;
    this.save([...this.ids(), id]);
    return true;
  }

  remove(id: number): void {
    this.save(this.ids().filter((i) => i !== id));
  }

  clear(): void {
    this.save([]);
  }

  private save(ids: number[]): void {
    this.ids.set(ids);
    localStorage.setItem(KEY, JSON.stringify(ids));
  }
}

function read(): number[] {
  try {
    const v: unknown = JSON.parse(localStorage.getItem(KEY) ?? '[]');
    return Array.isArray(v) ? v.filter(Number.isInteger).slice(0, COMPARE_MAX) : [];
  } catch {
    return [];
  }
}
