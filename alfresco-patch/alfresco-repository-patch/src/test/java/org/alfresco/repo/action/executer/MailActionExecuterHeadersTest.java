package org.alfresco.repo.action.executer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;

import org.junit.Test;

/**
 * beCPG - Unit tests of the extra headers a caller can add to a mail.
 */
public class MailActionExecuterHeadersTest
{
    private static final String LIST_UNSUBSCRIBE = "List-Unsubscribe";

    private static final String LIST_UNSUBSCRIBE_POST = "List-Unsubscribe-Post";

    private static final String UNSUBSCRIBE_LINK = "<https://plm.example.com/alfresco/service/becpg/activities/unsubscribe?token=abc>";

    private static final String ONE_CLICK = "List-Unsubscribe=One-Click";

    private static final String EXISTING_HEADER = "X-MJ-CustomID";

    private final MimeMessage message = new MimeMessage((Session) null);

    @Test
    public void setsEveryRequestedHeader() throws MessagingException
    {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put(LIST_UNSUBSCRIBE, UNSUBSCRIBE_LINK);
        headers.put(LIST_UNSUBSCRIBE_POST, ONE_CLICK);

        MailActionExecuter.applyHeaders(message, headers);

        assertEquals(UNSUBSCRIBE_LINK, message.getHeader(LIST_UNSUBSCRIBE, null));
        assertEquals(ONE_CLICK, message.getHeader(LIST_UNSUBSCRIBE_POST, null));
    }

    @Test
    public void leavesTheMessageAsIsWithoutHeaders() throws MessagingException
    {
        message.setHeader(EXISTING_HEADER, "plm.example.com");

        MailActionExecuter.applyHeaders(message, null);
        MailActionExecuter.applyHeaders(message, Map.of());
        MailActionExecuter.applyHeaders(message, Map.of(LIST_UNSUBSCRIBE_POST, ONE_CLICK));

        assertEquals("plm.example.com", message.getHeader(EXISTING_HEADER, null));
        assertEquals(ONE_CLICK, message.getHeader(LIST_UNSUBSCRIBE_POST, null));
    }

    @Test
    public void refusesAHeaderOtherThanTheUnsubscribeOnes() throws MessagingException
    {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Bcc", "attacker@example.com");
        headers.put("Reply-To", "attacker@example.com");
        headers.put(LIST_UNSUBSCRIBE, UNSUBSCRIBE_LINK);

        MailActionExecuter.applyHeaders(message, headers);

        assertNull(message.getHeader("Bcc"));
        assertNull(message.getHeader("Reply-To"));
        assertEquals(UNSUBSCRIBE_LINK, message.getHeader(LIST_UNSUBSCRIBE, null));
    }

    @Test
    public void refusesALineBreakInAHeader() throws MessagingException
    {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put(LIST_UNSUBSCRIBE, UNSUBSCRIBE_LINK + "\r\nBcc: attacker@example.com");
        headers.put("X-Injected\nBcc", "attacker@example.com");
        headers.put(LIST_UNSUBSCRIBE_POST, ONE_CLICK);

        MailActionExecuter.applyHeaders(message, headers);

        assertNull(message.getHeader(LIST_UNSUBSCRIBE));
        assertNull(message.getHeader("Bcc"));
        assertEquals(ONE_CLICK, message.getHeader(LIST_UNSUBSCRIBE_POST, null));
    }
}
