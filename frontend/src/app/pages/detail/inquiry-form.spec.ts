import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { InquiryForm } from './inquiry-form';

describe('InquiryForm', () => {
  it('posts phone as null when left blank', () => {
    const f = TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] }).createComponent(InquiryForm);
    f.componentRef.setInput('listingId', 7);
    f.componentRef.setInput('carTitle', '2021 Toyota Camry SE');
    f.detectChanges();
    const form = (f.componentInstance as unknown as { form: InquiryForm['form'] }).form;
    form.patchValue({ name: 'Ann', email: 'ann@example.com', phone: '   ' });
    void f.componentInstance.submit();
    const req = TestBed.inject(HttpTestingController).expectOne('/api/listings/7/inquiries');
    expect(req.request.body).toMatchObject({ name: 'Ann', email: 'ann@example.com', phone: null });
    req.flush({});
  });
});
