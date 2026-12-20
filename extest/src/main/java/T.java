import okhttp3.*;
import org.schabi.newpipe.extractor.*;
import org.schabi.newpipe.extractor.downloader.*;
import org.schabi.newpipe.extractor.localization.*;
import org.schabi.newpipe.extractor.stream.*;
import java.util.*;

public class T {
    static OkHttpClient c = new OkHttpClient();
    static class D extends Downloader {
        public org.schabi.newpipe.extractor.downloader.Response execute(org.schabi.newpipe.extractor.downloader.Request r) throws java.io.IOException {
            RequestBody b = r.dataToSend() == null ? null : RequestBody.create(r.dataToSend());
            okhttp3.Request.Builder rb = new okhttp3.Request.Builder().method(r.httpMethod(), b).url(r.url())
                .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0");
            for (Map.Entry<String, List<String>> e : r.headers().entrySet()) { rb.removeHeader(e.getKey()); for (String v : e.getValue()) rb.addHeader(e.getKey(), v); }
            try (okhttp3.Response res = c.newCall(rb.build()).execute()) {
                String body = res.body() == null ? null : res.body().string();
                return new org.schabi.newpipe.extractor.downloader.Response(res.code(), res.message(), res.headers().toMultimap(), body, res.request().url().toString());
            }
        }
    }
    public static void main(String[] a) {
        NewPipe.init(new D(), new Localization("pt", "BR"), new ContentCountry("IE"));
        for (String id : new String[]{"dQw4w9WgXcQ", "aAkMkVFwAoo", "kJQP7kiw5Fk", "9bZkp7q19f0"}) {
            try {
                StreamInfo i = StreamInfo.getInfo("https://www.youtube.com/watch?v=" + id);
                String u = i.getVideoOnlyStreams().isEmpty() ? "-" : i.getVideoOnlyStreams().get(0).getContent();
                okhttp3.Response r = c.newCall(new okhttp3.Request.Builder().url(u + "&range=0-5000")
                    .header("User-Agent", org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper.isVisionOsStreamingUrl(u)
                        ? org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper.getVisionOsUserAgent(null) : "Mozilla/5.0").build()).execute();
                System.out.println("OK " + id + " videoOnly=" + i.getVideoOnlyStreams().size() + " audio=" + i.getAudioStreams().size() + " http=" + r.code());
                r.close();
            } catch (Throwable e) {
                System.out.println("FALHA " + id + " " + e);
            }
        }
    }
}
