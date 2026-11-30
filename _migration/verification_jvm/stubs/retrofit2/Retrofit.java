package retrofit2;
public class Retrofit { public static class Builder { public Builder baseUrl(String u){return this;} public Builder client(okhttp3.OkHttpClient c){return this;} public Builder addConverterFactory(Object f){return this;} public Retrofit build(){return new Retrofit();} } public <S> S create(Class<S> c){ return null; } }
