package com.dmdr.weather.provider.test.resource;

import com.dmdr.weather.provider.test.api.WeatherResponse;
import com.dmdr.weather.provider.test.api.ForecastResponse;
import com.dmdr.weather.provider.test.model.WeatherRecord;
import com.dmdr.weather.provider.test.service.WeatherService;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/v1/test/weather")
@Produces(MediaType.APPLICATION_JSON)
public class WeatherResource {

    @Inject
    WeatherService service;

    @GET
    @Path("/current")
    public Response current(@QueryParam("location") String location) {
        if (invalid(location)) return bad("Missing location");
        try {
            WeatherRecord record = service.getOrGenerateCurrent(location.trim());
            return Response.ok(WeatherResponse.fromEntity(record)).build();
        } catch (IllegalArgumentException iae) {
            return bad(iae.getMessage());
        }
    }

    @Inject
    com.dmdr.weather.provider.test.service.ForecastService forecastService;

    @GET
    @Path("/forecast")
    public Response forecast(@QueryParam("date") String date, @QueryParam("location") String location) {
        if (invalid(location)) return bad("Missing location");
        if (invalid(date)) return bad("Missing date");
        try {
            var forecast = forecastService.getForecastForDay(location.trim(), date.trim());
            return Response.ok(ForecastResponse.fromEntity(forecast)).build();
        } catch (IllegalArgumentException iae) {
            return bad(iae.getMessage());
        } catch (Exception e) {
            return Response.serverError().entity("Failed to process request").build();
        }
    }


    private boolean invalid(String v) { return v == null || v.isBlank(); }
    private Response bad(String msg) { return Response.status(Response.Status.BAD_REQUEST).entity(msg).build(); }
}
