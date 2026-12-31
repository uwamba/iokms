package rw.ulk.iokms.taxonomy.domain;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** LINK: an absolute http or https address with a host. */
final class LinkRule implements FieldRule {

  private static final Set<String> SCHEMES = Set.of("http", "https");
  private static final Optional<String> INVALID = Optional.of("must be an http or https link");

  @Override
  public Optional<String> violation(FieldDefinition field, String value) {
    try {
      URI uri = new URI(value.strip());
      String scheme = uri.getScheme();
      boolean valid = scheme != null && SCHEMES.contains(scheme.toLowerCase(Locale.ROOT));
      return valid && uri.getHost() != null ? Optional.empty() : INVALID;
    } catch (URISyntaxException e) {
      return INVALID;
    }
  }
}
