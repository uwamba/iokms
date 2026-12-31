package rw.ulk.iokms.shared.adapter.in.web;

import java.util.List;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Registers {@link SignedInUserResolver} with Spring MVC. */
@Configuration
class WebConfig implements WebMvcConfigurer {

  private final SignedInUserResolver signedInUsers;

  WebConfig(SignedInUserResolver signedInUsers) {
    this.signedInUsers = signedInUsers;
  }

  @Override
  public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
    resolvers.add(signedInUsers);
  }
}
