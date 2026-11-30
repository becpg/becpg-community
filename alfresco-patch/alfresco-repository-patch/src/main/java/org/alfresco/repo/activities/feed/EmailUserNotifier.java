/*
 * #%L
 * Alfresco Repository
 * %%
 * Copyright (C) 2005 - 2016 Alfresco Software Limited
 * %%
 * This file is part of the Alfresco software. 
 * If the software was purchased under a paid Alfresco license, the terms of 
 * the paid license agreement will prevail.  Otherwise, the software is 
 * provided under the following open source license terms:
 * 
 * Alfresco is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * Alfresco is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 * 
 * You should have received a copy of the GNU Lesser General Public License
 * along with Alfresco. If not, see <http://www.gnu.org/licenses/>.
 * #L%
 */
package org.alfresco.repo.activities.feed;

import java.io.Serializable;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.action.executer.MailActionExecuter;
import org.alfresco.repo.security.authentication.AuthenticationContext;
import org.alfresco.service.cmr.action.Action;
import org.alfresco.service.cmr.action.ActionService;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.security.AuthorityService;
import org.alfresco.service.cmr.security.MutableAuthenticationService;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.cmr.security.PersonService;
import org.alfresco.service.namespace.QName;
import org.alfresco.util.EmailHelper;
import org.alfresco.util.ParameterCheck;
import org.alfresco.util.PropertyCheck;
import org.apache.commons.logging.Log;
import org.springframework.beans.factory.InitializingBean;

/**
 * Notifies the given user by sending activity feed information to their registered email address.
 * 
 * @since 4.0
 */
public class EmailUserNotifier extends AbstractUserNotifier implements InitializingBean
{
    private List<String> excludedEmailSuffixes;

    private AuthenticationContext authenticationContext;
    private ActionService actionService;
    private EmailHelper emailHelper;
    private AuthorityService authorityService;
	private MutableAuthenticationService authenticationService;
	private PersonService personService;
	
	/** beCPG - Name of the mail action parameter holding the extra headers, read by MailActionExecuter. */
	private static final String PARAM_HEADERS = "headers";

	// beCPG
	private static final String LIST_UNSUBSCRIBE_HEADER = "List-Unsubscribe";

	// beCPG
	private static final String LIST_UNSUBSCRIBE_POST_HEADER = "List-Unsubscribe-Post";

	// beCPG
	private static final String ONE_CLICK_UNSUBSCRIBE = "List-Unsubscribe=One-Click";

	/** beCPG - Template model entry holding the unsubscribe URL of the recipient. */
	private static final String MODEL_UNSUBSCRIBE_URL = "unsubscribeUrl";

	// beCPG
	private Function<String, String> unsubscribeUrlProvider;

	public void setPersonService(PersonService personService) {
		this.personService = personService;
	}

	/**
	 * beCPG - Gives the one-click unsubscribe URL of a recipient (RFC 8058). Without it, the activity emails carry no
	 * unsubscribe header and their footer button opens the Share notification settings.
	 *
	 * @param unsubscribeUrlProvider
	 *            maps a user name to the absolute unsubscribe URL of that user
	 */
	public void setUnsubscribeUrlProvider(Function<String, String> unsubscribeUrlProvider) {
		this.unsubscribeUrlProvider = unsubscribeUrlProvider;
	}

	public void setAuthenticationService(MutableAuthenticationService authenticationService) {
		this.authenticationService = authenticationService;
	}
    
    public void setAuthorityService(AuthorityService authorityService) {
		this.authorityService = authorityService;
	}

    public void setAuthenticationContext(AuthenticationContext authenticationContext)
	{
		this.authenticationContext = authenticationContext;
	}
	
	public void setActionService(ActionService actionService)
	{
		this.actionService = actionService;
	}

    public void setEmailHelper(EmailHelper emailHelper)
    {
        this.emailHelper = emailHelper;
    }

    public static Log getLogger()
    {
		return logger;
	}

	public static void setLogger(Log logger)
	{
		EmailUserNotifier.logger = logger;
	}

	public List<String> getExcludedEmailSuffixes()
	{
		return excludedEmailSuffixes;
	}

	public void setExcludedEmailSuffixes(List<String> excludedEmailSuffixes)
	{
		this.excludedEmailSuffixes = excludedEmailSuffixes;
	}

	/**
     * Perform basic checks to ensure that the necessary dependencies were injected.
     */
    protected void checkProperties()
    {
    	super.checkProperties();

        PropertyCheck.mandatory(this, "authenticationContext", authenticationContext);
        PropertyCheck.mandatory(this, "actionService", actionService);
    }
    
    /*
     * (non-Javadoc)
     * @see org.springframework.beans.factory.InitializingBean#afterPropertiesSet()
     */
    public void afterPropertiesSet() throws Exception
    {
    	checkProperties();
    }
    
	protected boolean skipUser(NodeRef personNodeRef)
	{
		Map<QName, Serializable> personProps = nodeService.getProperties(personNodeRef);
		String feedUserId = (String)personProps.get(ContentModel.PROP_USERNAME);
		String emailAddress = (String)personProps.get(ContentModel.PROP_EMAIL);
		Boolean emailFeedDisabled = (Boolean)personProps.get(ContentModel.PROP_EMAIL_FEED_DISABLED);

        if ((emailFeedDisabled != null) && (emailFeedDisabled == true))
        {
            return true;
        }
        
        if (authenticationContext.isSystemUserName(feedUserId) || authenticationContext.isGuestUserName(feedUserId)
        		// beCPG
        		|| isExternalUser(feedUserId) || !isAccountEnabled(feedUserId))
        {
            // skip "guest" or "System" user
        	// beCPG : or external user
            return true;
        }
        
        if ((emailAddress == null) || (emailAddress.length() <= 0))
        {
            // skip user that does not have an email address
            if (logger.isDebugEnabled())
            {
                logger.debug("Skip for '"+feedUserId+"' since they have no email address set");
            }
            return true;
        }
        
        String lowerEmailAddress = emailAddress.toLowerCase();
        for (String excludedEmailSuffix : excludedEmailSuffixes)
        {
            if (lowerEmailAddress.endsWith(excludedEmailSuffix.toLowerCase()))
            {
                // skip user whose email matches exclude suffix
                if (logger.isDebugEnabled())
                {
                    logger.debug("Skip for '"+feedUserId+"' since email address is excluded ("+emailAddress+")");
                }
                return true;
            }
        }
        
        return false;
    }
	
	//beCPG
	private boolean isExternalUser(String userName) {
		for (String currAuth : authorityService.getAuthoritiesForUser(userName)) {
			if ((PermissionService.GROUP_PREFIX + "ExternalUser").equals(currAuth)) {
				return true;
			}
		}
		return false;
	}
	
	//beCPG
	private boolean isAccountEnabled(String userName) {
		if (userName != null && personService.personExists(userName)) {
			NodeRef person = personService.getPerson(userName);
			if (!authenticationService.isAuthenticationMutable(userName)
					&& nodeService.hasAspect(person, ContentModel.ASPECT_PERSON_DISABLED)) {
				return false;
			}
			return authenticationService.getAuthenticationEnabled(userName);
		}
		return false;
	}
	
	protected Long getFeedId(NodeRef personNodeRef)
	{
		Map<QName, Serializable> personProps = nodeService.getProperties(personNodeRef);

		// where did we get up to ?
		Long emailFeedDBID = (Long)personProps.get(ContentModel.PROP_EMAIL_FEED_ID);
		if (emailFeedDBID != null)
		{
			// increment min feed id
			emailFeedDBID++;
		}
		else
		{
			emailFeedDBID = -1L;
		}
		
		return emailFeedDBID;
	}
    
	protected void notifyUser(NodeRef personNodeRef, String subjectText,  Object[] subjectParams, Map<String, Object> model, String templateNodeRef)
    {
        ParameterCheck.mandatory("personNodeRef", personNodeRef);

		Map<QName, Serializable> personProps = nodeService.getProperties(personNodeRef);
		String emailAddress = (String)personProps.get(ContentModel.PROP_EMAIL);
		String userName = (String)personProps.get(ContentModel.PROP_USERNAME);
        Locale locale = emailHelper.getUserLocaleOrDefault(userName);

        Action mail = actionService.createAction(MailActionExecuter.NAME);
        
        mail.setParameterValue(MailActionExecuter.PARAM_TO, emailAddress);
        mail.setParameterValue(MailActionExecuter.PARAM_SUBJECT, subjectText);
        mail.setParameterValue(MailActionExecuter.PARAM_SUBJECT_PARAMS, subjectParams);
        mail.setParameterValue(MailActionExecuter.PARAM_LOCALE, locale);

        //mail.setParameterValue(MailActionExecuter.PARAM_TEXT, buildMailText(emailTemplateRef, model));
        mail.setParameterValue(MailActionExecuter.PARAM_TEMPLATE, templateNodeRef);
        mail.setParameterValue(MailActionExecuter.PARAM_TEMPLATE_MODEL, (Serializable)model);

        // beCPG
        offerUnsubscribe(mail, userName, model);

        actionService.executeAction(mail, null);
    }

    /**
     * beCPG - Adds the one-click unsubscribe link (RFC 8058) to the mail headers and to the template model. A failure
     * to build the link must not cost the user the email: it is then sent without it.
     *
     * @param mail
     *            the mail action being prepared
     * @param userName
     *            the recipient
     * @param model
     *            the template model of the caller, left untouched
     */
    private void offerUnsubscribe(Action mail, String userName, Map<String, Object> model)
    {
        if (unsubscribeUrlProvider == null)
        {
            return;
        }
        try
        {
            String unsubscribeUrl = unsubscribeUrlProvider.apply(userName);

            HashMap<String, String> headers = new HashMap<>();
            headers.put(LIST_UNSUBSCRIBE_HEADER, "<" + unsubscribeUrl + ">");
            headers.put(LIST_UNSUBSCRIBE_POST_HEADER, ONE_CLICK_UNSUBSCRIBE);

            HashMap<String, Object> mailModel = new HashMap<>(model);
            mailModel.put(MODEL_UNSUBSCRIBE_URL, unsubscribeUrl);

            mail.setParameterValue(PARAM_HEADERS, headers);
            mail.setParameterValue(MailActionExecuter.PARAM_TEMPLATE_MODEL, mailModel);
        }
        catch (RuntimeException e)
        {
            logger.error("Cannot build the activities unsubscribe link for user " + userName + ", email sent without it", e);
        }
    }

}
