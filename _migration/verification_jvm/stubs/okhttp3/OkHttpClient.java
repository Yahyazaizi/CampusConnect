package okhttp3;
import java.util.concurrent.TimeUnit;
public class OkHttpClient { public static class Builder { public Builder connectTimeout(long t, TimeUnit u){return this;} public Builder readTimeout(long t, TimeUnit u){return this;} public Builder callTimeout(long t, TimeUnit u){return this;} public OkHttpClient build(){return new OkHttpClient();} } }
