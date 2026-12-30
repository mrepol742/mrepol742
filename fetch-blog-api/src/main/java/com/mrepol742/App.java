package com.mrepol742;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.zip.GZIPInputStream;
import org.json.JSONArray;
import org.json.JSONObject;

public class App {

    static HttpClient client;

    public static void main(String[] args) throws Exception {
        String bearer = null;

        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--bearer") && i + 1 < args.length) {
                bearer = args[++i];
            }
        }

        if (bearer == null) {
            System.out.println("Bearer token is required!");
            System.exit(0);
        }

        client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(10))
            .build();

        String newBlogs = fetchText(
            "https://blog.melvinjonesrepol.com/api/posts?limit=10",
            bearer
        );

        JSONObject response = new JSONObject(newBlogs);
        JSONArray posts = response.getJSONArray("posts");
        updateReadme(posts);
        // for (int i = 0; i < posts.length(); i++) {
        //     JSONObject post = posts.getJSONObject(i);
        //     JSONObject data = post.getJSONObject("data");

        //     for (String key1 : data.keySet()) {
        //         if (key1.equals("featured_image")) {
        //             JSONObject image = data.optJSONObject("featured_image");

        //             if (image != null) {
        //                 JSONObject meta = image.optJSONObject("meta");

        //                 if (meta != null) {
        //                     String storageKey = meta.optString(
        //                         "storageKey",
        //                         null
        //                     );
        //                     System.out.println(storageKey);
        //                 }
        //             }
        //         }
        //         System.out.println(key1);
        //     }

        //     System.out.println("--------------------");
        // }
    }

    static void updateReadme(JSONArray posts) throws IOException {
        StringBuilder html = new StringBuilder("<table>\n");

        for (int i = 0; i < posts.length(); i++) {
            if (i % 2 == 0) html.append("<tr>\n");

            JSONObject data = posts.getJSONObject(i).getJSONObject("data");

            String title = data.optString("title", "Untitled");
            String excerpt = data.optString("excerpt", "");
            String slug = data.optString("slug", "");

            String image = getImageCover(data);

            String url = "https://blog.melvinjonesrepol.com/posts/" + slug;
            String imageUrl =
                image != null
                    ? "https://blog.melvinjonesrepol.com/_emdash/api/media/file/" +
                      image
                    : null;

            html.append("<td width=\"50%\" valign=\"top\">\n");

            if (image != null) {
                html.append("<a href=\"")
                    .append(url)
                    .append("\">")
                    .append("<img src=\"")
                    .append(imageUrl)
                    .append("\" width=\"100%\" alt=\"")
                    .append(title)
                    .append("\"/>")
                    .append("</a><br/>\n");
            }

            html.append("<strong><a href=\"")
                .append(url)
                .append("\">")
                .append(title)
                .append("</a></strong><br/>\n")
                .append(truncateExcerpt(excerpt, 140))
                .append("\n");

            html.append("</td>\n");

            if (i % 2 == 1 || i == posts.length() - 1) {
                if (i % 2 == 0) html.append("<td width=\"50%\"></td>\n");
                html.append("</tr>\n");
            }
        }

        html.append("</table>");

        Path readme = Path.of("..", "README.md").toAbsolutePath().normalize();
        String content = Files.readString(readme);

        String start = "<!--START_SECTION:footer-->";
        String end = "<!--END_SECTION:footer-->";

        int startIndex = content.indexOf(start);
        int endIndex = content.indexOf(end);

        if (startIndex == -1 || endIndex == -1 || endIndex < startIndex) {
            throw new IllegalStateException("README markers not found");
        }

        String updated =
            content.substring(0, startIndex + start.length()) +
            "\n\n" +
            html +
            "\n\n" +
            content.substring(endIndex);

        Files.writeString(readme, updated);

        System.out.println("README.md updated successfully!");
    }

    static String getImageCover(JSONObject data) {
        JSONObject image = data.optJSONObject("featured_image");

        if (image != null) {
            JSONObject meta = image.optJSONObject("meta");

            if (meta != null) {
                return meta.optString("storageKey", null);
            }
        }

        return null;
    }

    static String truncateExcerpt(String excerpt, int maxLength) {
        if (excerpt == null || excerpt.isBlank()) return "";

        excerpt = excerpt.trim();

        if (excerpt.length() <= maxLength) return excerpt;

        int end = excerpt.lastIndexOf(' ', maxLength);

        if (end <= 0) end = maxLength;

        return excerpt.substring(0, end).trim() + "...";
    }

    static String fetchText(String url, String bearer) {
        try {
            byte[] b = fetchBytes(url, bearer);
            return b == null ? null : new String(b, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    static byte[] fetchBytes(String url, String bearer) throws Exception {
        HttpResponse<byte[]> r = client.send(
            HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(60))
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (compatible; GithubActionWorkflow/1.0; mrepol742/mrepol742)"
                )
                .header("Authorization", "Bearer " + bearer)
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofByteArray()
        );
        if (r.statusCode() != 200) return null;
        byte[] b = r.body();
        if (
            b.length > 2 && (b[0] & 0xff) == 0x1f && (b[1] & 0xff) == 0x8b
        ) try (
            GZIPInputStream g = new GZIPInputStream(new ByteArrayInputStream(b))
        ) {
            b = g.readAllBytes();
        }
        return b;
    }
}
