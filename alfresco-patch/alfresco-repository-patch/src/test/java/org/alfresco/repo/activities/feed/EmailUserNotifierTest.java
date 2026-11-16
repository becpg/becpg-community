package org.alfresco.repo.activities.feed;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.action.ActionImpl;
import org.alfresco.repo.action.executer.MailActionExecuter;
import org.alfresco.service.cmr.action.Action;
import org.alfresco.service.cmr.action.ActionService;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.QName;
import org.alfresco.util.EmailHelper;
import org.junit.Before;
import org.junit.Test;

/**
 * beCPG - Unit tests of the one-click unsubscribe added to the activity emails.
 */
public class EmailUserNotifierTest
{
    private static final String USER = "jdoe";

    private static final String UNSUBSCRIBE_URL = "https://plm.example.com/alfresco/service/becpg/activities/unsubscribe?token=t-jdoe";

    private static final String PARAM_HEADERS = "headers";

    private static final String MODEL_UNSUBSCRIBE_URL = "unsubscribeUrl";

    private static final String MODEL_SHARE_URL = "shareUrl";

    private static final NodeRef PERSON = new NodeRef("workspace://SpacesStore/jdoe-person");

    private final ActionService actionService = mock(ActionService.class);

    private final Action mail = new ActionImpl(null, "mail-id", MailActionExecuter.NAME);

    private final Map<String, Object> model = new HashMap<>();

    private EmailUserNotifier notifier;

    @Before
    public void initNotifier()
    {
        NodeService nodeService = mock(NodeService.class);
        Map<QName, Serializable> personProps = new HashMap<>();
        personProps.put(ContentModel.PROP_USERNAME, USER);
        personProps.put(ContentModel.PROP_EMAIL, "jdoe@example.com");
        when(nodeService.getProperties(PERSON)).thenReturn(personProps);

        EmailHelper emailHelper = mock(EmailHelper.class);
        when(emailHelper.getUserLocaleOrDefault(USER)).thenReturn(Locale.FRENCH);
        when(actionService.createAction(MailActionExecuter.NAME)).thenReturn(mail);

        notifier = new EmailUserNotifier();
        notifier.setNodeService(nodeService);
        notifier.setActionService(actionService);
        notifier.setEmailHelper(emailHelper);
        model.put(MODEL_SHARE_URL, "https://plm.example.com/share");
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> sentHeaders()
    {
        return (Map<String, String>) mail.getParameterValue(PARAM_HEADERS);
    }

    private String sentHeader(String name)
    {
        Map<String, String> headers = sentHeaders();
        return headers == null ? null : headers.get(name);
    }

    private void assertUnsubscribeOffered()
    {
        assertEquals("<" + UNSUBSCRIBE_URL + ">", sentHeader("List-Unsubscribe"));
        assertEquals(UNSUBSCRIBE_URL, sentModel().get(MODEL_UNSUBSCRIBE_URL));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> sentModel()
    {
        return (Map<String, Object>) mail.getParameterValue(MailActionExecuter.PARAM_TEMPLATE_MODEL);
    }

    private void notifyUser()
    {
        notifier.notifyUser(PERSON, "activities.subject", null, model, "workspace://SpacesStore/template");
    }

    @Test
    public void addsTheOneClickUnsubscribeHeaders()
    {
        notifier.setUnsubscribeUrlProvider(userName -> USER.equals(userName) ? UNSUBSCRIBE_URL : null);

        notifyUser();

        verify(actionService).executeAction(mail, null);
        assertEquals("<" + UNSUBSCRIBE_URL + ">", sentHeader("List-Unsubscribe"));
        assertEquals("List-Unsubscribe=One-Click", sentHeader("List-Unsubscribe-Post"));
    }

    @Test
    public void givesTheUnsubscribeUrlToTheTemplateWithoutChangingTheCallerModel()
    {
        notifier.setUnsubscribeUrlProvider(userName -> UNSUBSCRIBE_URL);

        notifyUser();

        assertEquals(UNSUBSCRIBE_URL, sentModel().get(MODEL_UNSUBSCRIBE_URL));
        assertEquals(model.get(MODEL_SHARE_URL), sentModel().get(MODEL_SHARE_URL));
        assertFalse(model.containsKey(MODEL_UNSUBSCRIBE_URL));
    }

    @Test
    public void sendsThePlainEmailWithoutProvider()
    {
        notifyUser();

        verify(actionService).executeAction(mail, null);
        assertNull(sentHeaders());
        assertEquals(model, sentModel());

        notifier.setUnsubscribeUrlProvider(userName -> UNSUBSCRIBE_URL);
        notifyUser();
        assertUnsubscribeOffered();
    }

    @Test
    public void stillSendsTheEmailWhenTheProviderFails()
    {
        notifier.setUnsubscribeUrlProvider(userName -> {
            throw new IllegalStateException("attribute service unavailable");
        });

        notifyUser();

        verify(actionService).executeAction(mail, null);
        assertNull(sentHeaders());
        assertEquals(model, sentModel());

        notifier.setUnsubscribeUrlProvider(userName -> UNSUBSCRIBE_URL);
        notifyUser();
        assertUnsubscribeOffered();
    }
}
