import okhttp3.*;
import org.schabi.newpipe.extractor.*;
import org.schabi.newpipe.extractor.localization.*;
import org.schabi.newpipe.extractor.search.*;
import org.schabi.newpipe.extractor.stream.*;
import java.util.*;
import java.time.*;

public class T {
    static OkHttpClient c = new OkHttpClient();
    static class D extends org.schabi.newpipe.extractor.downloader.Downloader {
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
    public static void main(String[] a) throws Exception {
        NewPipe.init(new D(), new Localization("pt", "BR"), new ContentCountry("IE"));
        for (String id : new String[]{"dQw4w9WgXcQ", "kJQP7kiw5Fk"}) {
            try {
                org.schabi.newpipe.extractor.comments.CommentsInfo ci = org.schabi.newpipe.extractor.comments.CommentsInfo.getInfo("https://www.youtube.com/watch?v=" + id);
                System.out.println("== " + id + " disabled=" + ci.isCommentsDisabled() + " n=" + ci.getRelatedItems().size() + " errors=" + ci.getErrors());
                for (int k = 0; k < Math.min(3, ci.getRelatedItems().size()); k++) {
                    org.schabi.newpipe.extractor.comments.CommentsInfoItem c = ci.getRelatedItems().get(k);
                    System.out.println("   " + c.getUploaderName() + " | " + c.getCommentText().content() + " | " + c.getLikeCount() + " | replies " + c.getReplyCount());
                }
            } catch (Exception e) { System.out.println("== " + id + " ERRO " + e); }
        }
    }
}
