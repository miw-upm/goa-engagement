package es.upm.api.adapter.out.support.feign;

import es.upm.api.configurations.TokenManager;
import es.upm.api.domain.model.external.CompanyProfileFullSnapshot;
import feign.RequestInterceptor;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.cloud.openfeign.clientconfig.FeignClientConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;

@FeignClient(name = GoaSupportClient.GOA_SUPPORT, contextId = "goaSupportCompany",
        configuration = GoaSupportCompanyClient.TechnicalAuthentication.class)
public interface GoaSupportCompanyClient {
    @GetMapping(GoaSupportClient.COMPANY_PROFILE + "/full")
    CompanyProfileFullSnapshot readFullCompanyProfile();

    class TechnicalAuthentication {
        @Bean
        FeignClientConfigurer companyProfileFeignConfigurer() {
            return new FeignClientConfigurer() {
                @Override
                public boolean inheritParentConfiguration() {
                    return false;
                }
            };
        }

        @Bean
        RequestInterceptor companyProfileAuthentication(TokenManager tokenManager) {
            return template -> template.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenManager.getToken());
        }
    }
}
