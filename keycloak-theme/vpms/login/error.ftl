<#import "template.ftl" as layout>
<@layout.registrationLayout displayMessage=false; section>
    <#if section = "header">
        <div class="vpms-brand">
            <div class="parking-icon">⚠️</div>
            <h1 class="vpms-brand-title">Erro</h1>
            <p class="vpms-brand-subtitle">Vehicle Parking Management System</p>
        </div>
    <#elseif section = "form">
        <div id="kc-error-message">
            <div class="alert alert-error">
                <span>✗</span>
                <p class="instruction">${kcSanitize(message.summary)?no_esc}</p>
                <#if message.summary?? && message.summary?contains("access_denied")>
                    <p style="margin-top: 1rem; font-size: 0.875rem;">
                        Você não tem permissão para acessar este recurso. Entre em contato com o administrador do sistema se você acredita que isso é um erro.
                    </p>
                </#if>
            </div>
            
            <#if client?? && client.baseUrl?has_content>
                <p style="text-align: center; margin-top: 2rem;">
                    <a href="${client.baseUrl}" class="${properties.kcButtonClass!} ${properties.kcButtonPrimaryClass!}"
                       style="display: inline-block; padding: 0.75rem 2rem; text-decoration: none;">
                        Voltar para a aplicação
                    </a>
                </p>
            </#if>
            
            <#if skipLink??>
                <p style="text-align: center; margin-top: 1rem;">
                    <a href="${skipLink}" style="font-size: 0.875rem;">${kcSanitize(msg("doTryAgain"))?no_esc}</a>
                </p>
            </#if>
        </div>
    </#if>
</@layout.registrationLayout>
