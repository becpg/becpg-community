<#macro page confirmed>
<!DOCTYPE html>
<html>
<head>
   <meta charset="utf-8" />
   <meta name="viewport" content="width=device-width, initial-scale=1" />
   <meta name="robots" content="noindex" />
   <title>${title?html}</title>
   <style>
      body { margin: 0; padding: 48px 16px; background: #f4f4f4; color: #333333; font-family: Arial, Helvetica, sans-serif; }
      .box { max-width: 480px; margin: 0 auto; padding: 32px; background: #ffffff; border-top: 4px solid #ff642d; }
      h1 { margin: 0 0 16px; font-size: 20px; }
      p { margin: 0 0 24px; font-size: 14px; line-height: 1.5; }
      button { padding: 10px 20px; border: 0; background: #ff642d; color: #ffffff; font-size: 14px; font-weight: bold; cursor: pointer; }
   </style>
</head>
<body>
   <div class="box">
      <h1>${title?html}</h1>
      <#if confirmed>
      <p>${done?html}</p>
      <#else>
      <p>${question?html}</p>
      <form method="post" action="${url.service}?token=${token?url}">
         <button type="submit">${button?html}</button>
      </form>
      </#if>
   </div>
</body>
</html>
</#macro>
