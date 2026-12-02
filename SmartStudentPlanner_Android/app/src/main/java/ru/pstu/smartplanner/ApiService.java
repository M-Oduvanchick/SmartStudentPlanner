package ru.pstu.smartplanner;

import com.google.gson.JsonObject;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface ApiService {
    @POST("api/v1/auth/register")
    Call<UserResponse> register(@Body RegisterRequest request);

    @POST("api/v1/auth/login")
    Call<TokenResponse> login(@Body LoginRequest request);

    @GET("api/v1/users/me")
    Call<UserResponse> getMe(@Header("Authorization") String bearer);

    @GET("api/v1/schedule")
    Call<Schedule> getSchedule(@Header("Authorization") String bearer);

    @GET("api/v1/schedule/documents")
    Call<List<Schedule.Document>> findSchedule(@Header("Authorization") String bearer,
                                               @Query("group_name") String group);

    @POST("api/v1/schedule/import")
    Call<Schedule> importSchedule(@Header("Authorization") String bearer, @Body JsonObject data);

    @POST("api/v1/schedule/refresh")
    Call<Schedule> refreshSchedule(@Header("Authorization") String bearer);

    @GET("api/v1/{section}")
    Call<List<PlannerEntry>> getEntries(@Header("Authorization") String bearer,
                                        @Path("section") String section);

    @POST("api/v1/{section}")
    Call<PlannerEntry> createEntry(@Header("Authorization") String bearer,
                                   @Path("section") String section, @Body JsonObject data);

    @PATCH("api/v1/{section}/{id}")
    Call<PlannerEntry> updateEntry(@Header("Authorization") String bearer,
                                   @Path("section") String section, @Path("id") String id,
                                   @Body JsonObject data);

    @DELETE("api/v1/{section}/{id}")
    Call<Void> deleteEntry(@Header("Authorization") String bearer, @Path("section") String section,
                           @Path("id") String id);
}
