import { HttpClient } from '@angular/common/http';
import { Component, OnInit, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth.service';
import { problemMessage } from '../../core/format';
import { Problem } from '../../core/models';

@Component({
  selector: 'app-inquiry-form',
  imports: [ReactiveFormsModule],
  template: `
    <section class="panel" aria-labelledby="seller-title">
      <h2 id="seller-title">CarMart sales team</h2>
      <p class="muted">Ask about this car or book a test drive. We usually reply within one business day.</p>
      @if (sent()) {
        <p class="alert alert-ok" role="status">Thanks! Your message was sent. We emailed you a copy and a sales agent will contact you soon.</p>
      } @else {
        @if (error()) { <p class="alert" role="alert">{{ error() }}</p> }
        <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
          @for (f of fields; track f.name) {
            <div class="field">
              <label [for]="'inq-' + f.name">{{ f.label }}</label>
              @if (f.name === 'message') {
                <textarea [id]="'inq-' + f.name" [formControlName]="f.name" maxlength="2000"
                          [attr.aria-invalid]="invalid(f.name)" [attr.aria-describedby]="'inq-' + f.name + '-err'"></textarea>
              } @else {
                <input [id]="'inq-' + f.name" [type]="f.type" [formControlName]="f.name" [attr.autocomplete]="f.autocomplete"
                       [attr.aria-invalid]="invalid(f.name)" [attr.aria-describedby]="'inq-' + f.name + '-err'">
              }
              <span class="error" [id]="'inq-' + f.name + '-err'">{{ fieldError(f.name) }}</span>
            </div>
          }
          <button class="btn btn-primary" type="submit" [disabled]="busy()">{{ busy() ? 'Sending…' : 'Send message' }}</button>
        </form>
      }
    </section>
  `,
})
export class InquiryForm implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly user = inject(AuthService).user();
  readonly listingId = input.required<number>();
  readonly carTitle = input.required<string>();

  protected readonly fields = [
    { name: 'name', label: 'Your name', type: 'text', autocomplete: 'name' },
    { name: 'email', label: 'Email', type: 'email', autocomplete: 'email' },
    { name: 'phone', label: 'Phone (optional)', type: 'tel', autocomplete: 'tel' },
    { name: 'message', label: 'Message', type: '', autocomplete: '' },
  ] as const;
  protected readonly form = inject(FormBuilder).nonNullable.group({
    name: [this.user?.fullName ?? '', [Validators.required, Validators.maxLength(100)]],
    email: [this.user?.email ?? '', [Validators.required, Validators.email]],
    phone: ['', Validators.maxLength(30)],
    message: ['', [Validators.required, Validators.maxLength(2000)]],
  });
  protected readonly busy = signal(false);
  protected readonly sent = signal(false);
  protected readonly error = signal<string | null>(null);
  /** Field errors sent back by the API (400 with an errors map). */
  protected readonly serverErrors = signal<Record<string, string>>({});
  private submitted = false;

  ngOnInit(): void {
    this.form.controls.message.setValue(`I'm interested in the ${this.carTitle()}. Is it still available?`);
  }

  invalid(name: keyof typeof this.form.controls): boolean {
    return !!this.fieldError(name);
  }

  fieldError(name: keyof typeof this.form.controls): string {
    const server = this.serverErrors()[name];
    if (server) return server;
    const c = this.form.controls[name];
    if (!c.errors || !(this.submitted || c.touched)) return '';
    if (c.errors['required']) return 'This field is required.';
    if (c.errors['email']) return 'Enter a valid email address.';
    return 'This value is too long.';
  }

  async submit(): Promise<void> {
    this.submitted = true;
    this.serverErrors.set({});
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.busy.set(true);
    this.error.set(null);
    const v = this.form.getRawValue();
    try {
      await firstValueFrom(this.http.post(`/api/listings/${this.listingId()}/inquiries`, { ...v, phone: v.phone.trim() || null }));
      this.sent.set(true);
    } catch (e) {
      const p = (e as { status?: number; error?: Problem }).error;
      if (p?.errors) this.serverErrors.set(p.errors);
      this.error.set(problemMessage(e, 'Could not send your message. Please try again.'));
    } finally {
      this.busy.set(false);
    }
  }
}
