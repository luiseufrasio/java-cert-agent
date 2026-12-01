package demo.certagent.rest;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.Map;
import java.util.Optional;

/** {@code GET /api/info}: which LLM the runtime was configured with, shown in the page header. */
@Path("info")
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class InfoResource {

    @Inject
    @ConfigProperty(name = "payara.agentic.llm.provider", defaultValue = "none")
    String provider;

    @Inject
    @ConfigProperty(name = "payara.agentic.llm.model")
    Optional<String> model;

    @GET
    public Map<String, String> info() {
        return Map.of("provider", provider, "model", model.orElse("(default)"),
                "java", System.getProperty("java.vendor") + " " + Runtime.version());
    }
}
