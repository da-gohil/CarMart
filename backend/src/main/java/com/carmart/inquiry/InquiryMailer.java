package com.carmart.inquiry;

import com.carmart.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Plain-text inquiry emails, sent after commit on a background thread. A mail failure is logged, never surfaced. */
@Component
public class InquiryMailer {
    private static final Logger log = LoggerFactory.getLogger(InquiryMailer.class);

    private final JavaMailSender mail;
    private final AppProperties props;

    public InquiryMailer(JavaMailSender mail, AppProperties props) {
        this.mail = mail;
        this.props = props;
    }

    @Async
    @TransactionalEventListener
    public void onCreated(InquiryEvents.Created e) {
        send(e.customerEmail(), "We received your inquiry about the " + e.listingTitle(),
                // No guest-supplied text here (name or message): this goes to an unverified address.
                "Hello,\n\nThanks for your interest in the " + e.listingTitle()
                        + ". A CarMart sales agent will get back to you shortly.\n\nCarMart");
        send(props.staffNotifyEmail(), "New inquiry #" + e.inquiryId() + ": " + e.listingTitle(),
                "New inquiry from " + e.customerName() + " <" + e.customerEmail() + ">\n\n" + e.message()
                        + "\n\nOpen it: " + props.publicBaseUrl() + "/staff/inquiries/" + e.inquiryId());
    }

    @Async
    @TransactionalEventListener
    public void onReplied(InquiryEvents.Replied e) {
        send(e.customerEmail(), "Reply to your inquiry about the " + e.listingTitle(),
                "Hi " + e.customerName() + ",\n\n" + e.body()
                        + "\n\nSee the conversation in your CarMart account: " + props.publicBaseUrl() + "/account/inquiries");
    }

    private void send(String to, String subject, String text) {
        try {
            var m = new SimpleMailMessage();
            m.setFrom(props.mailFrom());
            m.setTo(to);
            m.setSubject(subject);
            m.setText(text);
            mail.send(m);
        } catch (RuntimeException ex) {
            log.warn("Could not send email '{}': {}", subject, ex.getMessage());
        }
    }

    @Configuration
    @EnableAsync
    static class AsyncConfig {}
}
