package rw.ulk.iokms.shared.adapter.in.web;

import org.springframework.core.MethodParameter;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import rw.ulk.iokms.access.application.SignedInUser;

/**
 * Lets any controller take a {@link SignedInUser} parameter, so no module reads tokens itself and
 * no module's web adapter depends on another's.
 */
@Component
class SignedInUserResolver implements HandlerMethodArgumentResolver {

  @Override
  public boolean supportsParameter(MethodParameter parameter) {
    return parameter.getParameterType().equals(SignedInUser.class);
  }

  @Override
  public SignedInUser resolveArgument(
      MethodParameter parameter,
      ModelAndViewContainer container,
      NativeWebRequest request,
      WebDataBinderFactory binders) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication instanceof JwtAuthenticationToken token) {
      return TokenUsers.from(token);
    }
    // Unreachable behind SecurityConfig, which lets only token holders reach controllers
    throw new IllegalStateException("No signed-in user for " + parameter.getExecutable());
  }
}
