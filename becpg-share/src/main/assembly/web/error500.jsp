<%--

    Copyright 2005 - 2020 Alfresco Software Limited.

    This file is part of the Alfresco software.
    If the software was purchased under a paid Alfresco license, the terms of the paid license agreement will prevail.
    Otherwise, the software is provided under the following open source license terms:

    Alfresco is free software: you can redistribute it and/or modify
    it under the terms of the GNU Lesser General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    Alfresco is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU Lesser General Public License for more details.

    You should have received a copy of the GNU Lesser General Public License
    along with Alfresco. If not, see <http://www.gnu.org/licenses/>.

--%>
<%@ page isErrorPage="true" pageEncoding="UTF-8"%>
<%@ page import="java.io.*" %>
<%@ page import="java.util.*" %>
<%@ page import="org.alfresco.web.site.*" %>
<%@ page import="org.springframework.extensions.webscripts.ui.common.StringUtils" %>
<%@ page import="org.apache.commons.logging.LogFactory" %>
<%@ page import="org.owasp.encoder.Encode" %>
<%
   String dashboardPath = "";
   // try retrieving user name from the session
   if (session != null)
   {
       String userid = (String)session.getAttribute(SlingshotUserFactory.SESSION_ATTRIBUTE_KEY_USER_ID);
       if (userid != null)
       {
           dashboardPath = "/page/user/" + userid + "/dashboard";
       }
   }
   ResourceBundle messages = ResourceBundle.getBundle("alfresco/messages/slingshot", request.getLocale());
%>
<!DOCTYPE html PUBLIC "-//W3C//DTD XHTML 1.0 Strict//EN" "http://www.w3.org/TR/xhtml1/DTD/xhtml1-strict.dtd">
<html xmlns="http://www.w3.org/1999/xhtml">
<head>
   <meta http-equiv="Content-Type" content="text/html; charset=utf-8" />
   <%-- beCPG: themed error page, in the beCPG palette rather than the stock Alfresco blue and flower decoration --%>
   <style type="text/css">
@font-face
{
   font-family: "Open Sans";
   font-style: normal;
   font-weight: 400;
   src: url("${pageContext.request.contextPath}/res/css/fonts/opensans.woff") format("woff");
}

@font-face
{
   font-family: "Open Sans";
   font-style: normal;
   font-weight: 600;
   src: url("${pageContext.request.contextPath}/res/css/fonts/opensansbold.woff") format("woff");
}

body
{
   font: 14px/1.5 "Open Sans", "Helvetica Neue", Arial, sans-serif;
   color: #24464d;
   background-color: #f6f4ef;
}

body,div,p
{
   margin: 0;
   padding: 0;
}

/* One header only: the logo bar with the orange rule of the application header (no empty navigation band) */
.alf-error-logo
{
   padding: 16px 24px;
   background-color: #ffffff;
   border-top: 3px solid #ff642d;
   border-bottom: 1px solid #e3e0d8;
}

.alf-error-logo img
{
   height: 27px;
   display: block;
}

.alf-error-wrapper
{
   max-width: 600px;
   margin: 8% auto 0;
   padding: 32px 40px;
   background-color: #ffffff;
   border: 1px solid #e3e0d8;
   border-radius: 5px;
   box-shadow: 0 1px 3px rgba(0, 66, 84, 0.10);
}

.alf-error-header
{
   font-size: 22px;
   font-weight: 600;
   color: #004254;
}

div.alf-error-detail
{
   margin-top: 16px;
}

div.alf-error-detail p
{
   padding: 6px 0;
}

.alf-error-nav
{
   margin: 24px 0 0;
   text-align: center;
}

.alf-primary-button
{
   display: inline-block;
   color: #ffffff;
   background-color: #004254;
   padding: 8px 16px;
   cursor: pointer;
   border-radius: 5px;
   text-decoration: none;
   font-weight: 600;
}

.alf-primary-button:hover,
.alf-primary-button:focus
{
   background-color: #24464d;
}

.alf-error-footer
{
   margin: 32px auto;
   text-align: center;
   color: #5a6b6e;
   font-size: 12px;
}

a
{
   color: #004254;
   text-decoration: none;
}

a:hover,
a:focus
{
   text-decoration: underline;
}
   </style>
   <title><%= messages.getString("page.error.500.title")%></title>
</head>
<body>
   <div class="alf-error-logo">
       <img src="${pageContext.request.contextPath}/res/components/images/becpg-footer-logo.png" alt="beCPG" />
   </div>
   <div class="alf-error-wrapper">
      <div class="alf-error-header"><%= messages.getString("page.error.500.header")%></div>
      <div class="alf-error-detail">
	        <%= messages.getString("page.error.500.detail")%>
            <div class="alf-error-nav">
                <a class="alf-primary-button" href="${pageContext.request.contextPath}<%=Encode.forHtml(dashboardPath)%>"><%= messages.getString("page.error.500.nav.dashboard")%></a>
            </div>
      </div>
   </div>
   <div class="alf-error-footer">
     <%= messages.getString("page.error.500.footer")%>
   </div>
   <div>
<%

if (exception != null)
    {
        LogFactory.getLog("org.alfresco.web.site").error(exception, exception.getCause());
    }
%>
   </div>
</body>
</html>
