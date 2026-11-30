<#macro page confirmed>
<!DOCTYPE html>
<html>
<head>
   <meta charset="utf-8" />
   <meta name="viewport" content="width=device-width, initial-scale=1" />
   <meta name="robots" content="noindex" />
   <title>${title?html}</title>
   <style>
      body { margin: 0; padding: 64px 16px; background: #f2f4f5; color: #4c4c4c; font-family: Arial, Helvetica, sans-serif; font-size: 14px; }
      .card { max-width: 480px; margin: 0 auto; padding: 40px 32px 32px; background: #ffffff; border-top: 4px solid #ff642d; border-radius: 8px; box-shadow: 0 2px 12px rgba(0, 66, 84, 0.12); text-align: center; }
      .logo { height: 64px; margin-bottom: 24px; }
      h1 { margin: 0 0 16px; color: #004254; font-size: 20px; font-weight: bold; }
      p { margin: 0 0 24px; line-height: 1.5; }
      .done { margin-bottom: 0; }
      .done::before { content: "\2713"; display: block; margin-bottom: 12px; color: #ff642d; font-size: 32px; }
      button { padding: 15px 32px; border: 1px solid #ff642d; border-radius: 5px; background: #ffffff; color: #ff642d; font-size: 16px; cursor: pointer; }
      button:hover, button:focus { background: #ff642d; color: #ffffff; outline: none; }
   </style>
</head>
<body>
   <div class="card">
      <img class="logo" src="${logoUrl?html}" alt="beCPG" />
      <h1>${title?html}</h1>
      <#if confirmed>
      <p class="done">${done?html}</p>
      <#else>
      <p>${question?html}</p>
      <form id="unsubscribe-form" method="post" enctype="multipart/form-data" action="?token=${token?url}">
         <button type="submit">${button?html}</button>
      </form>
      <script>
         <#-- Through the Share proxy, a user logged in to Share must send the CSRF token of the session. Share reads it
              from the query string of a multipart request, as its own upload forms do. -->
         (function () {
            var match = document.cookie.match(/(?:^|;\s*)Alfresco-CSRFToken=([^;]+)/);
            if (match) {
               var form = document.getElementById("unsubscribe-form");
               form.action = form.getAttribute("action") + "&Alfresco-CSRFToken=" + match[1];
            }
         })();
      </script>
      </#if>
   </div>
</body>
</html>
</#macro>
