
package cinematch.services;

import cinematch.Movie;
import cinematch.repositories.MovieRepository;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MovieImporter {

    private final MovieRepository movieRepository;
    private final ObjectMapper mapper = new ObjectMapper();

    public MovieImporter(MovieRepository movieRepository) {
        this.movieRepository = movieRepository;
    }

    public int importAll() {
        Map<Integer, String> posterUrls = loadPosterUrls();

        InputStream input = MovieImporter.class
                .getClassLoader()
                .getResourceAsStream("data/tmdb_5000_movies.csv");

        if (input == null) {
            throw new IllegalStateException(
                    "Movie CSV file was not found in resources/data."
            );
        }

        int importedCount = 0;

        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .build();

        try (
            Reader reader = new InputStreamReader(
                    input, StandardCharsets.UTF_8
            );
            CSVParser parser = format.parse(reader)
        ) {

            for (CSVRecord record : parser) {
                Integer id = toInt(record.get("id"));

                if (id == null) {
                    continue;
                }

                String releaseDate = text(record.get("release_date"));

                Integer year = null;

                if (releaseDate != null && releaseDate.length() >= 4) {
                    year = toInt(releaseDate.substring(0, 4));
                }

                List<String> genres = names(record.get("genres"));
                List<String> keywords = names(record.get("keywords"));

                Movie movie = new Movie(
                        id,
                        text(record.get("title")),
                        text(record.get("original_title")),
                        text(record.get("overview")),
                        text(record.get("tagline")),
                        genres,
                        keywords,
                        releaseDate,
                        year,
                        toInt(record.get("runtime")),
                        toDouble(record.get("vote_average")),
                        toInt(record.get("vote_count")),
                        toDouble(record.get("popularity")),
                        text(record.get("original_language")),
                        toLong(record.get("budget")),
                        toLong(record.get("revenue")),
                        text(record.get("homepage")),
                        text(record.get("status")),
                        posterUrls.get(id)

                );

                movieRepository.importMovie(movie, genres, keywords);

                importedCount++;

            }

        } catch (IOException e) {
            throw new RuntimeException(
                    "Could not read the movie CSV file.", e
            );
        }

        return importedCount;
    }

    private List<String> names(String json) {

        List<String> result = new ArrayList<>();

        if (json == null || json.isBlank()) {
            return result;
        }

        try {

            JsonNode array = mapper.readTree(json);

            for (JsonNode node : array) {

                JsonNode name = node.get("name");

                if (name != null && !name.isNull()) {
                    String value = name.asText().trim();

                    if (!value.isEmpty()) {
                        result.add(value);
                    }
                }
            }

        } catch (IOException e) {
            throw new IllegalArgumentException(
                    "Could not parse genres or keywords JSON: " + json, e
            );
        }

        return result;
    }

    private static String text(String value) {
        return (value == null || value.isBlank())
                ? null
                : value.trim();
    }

    private static Double toDouble(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Integer toInt(String value) {

        Double number = toDouble(value);

        return number == null ? null : number.intValue();
    }

    private static Long toLong(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
        /** For a database that already has movies: fill only the missing poster URLs. */
    public int fillMissingPosters() {
        Map<Integer, String> posterUrls = loadPosterUrls();
        if (posterUrls.isEmpty()) {
            return 0;
        }
        return movieRepository.fillMissingPosterUrls(posterUrls);
    }

    /** Reads data/movie_posters.csv (id,poster_url). A missing file is not an error. */
    private Map<Integer, String> loadPosterUrls() {
        Map<Integer, String> result = new HashMap<>();

        InputStream input = MovieImporter.class
                .getClassLoader()
                .getResourceAsStream("data/movie_posters.csv");

        if (input == null) {
            System.out.println("No data/movie_posters.csv found. Movies will have no posters.");
            return result;
        }

        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .build();

        try (Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8);
             CSVParser parser = format.parse(reader)) {

            for (CSVRecord record : parser) {
                Integer id = toInt(record.get("id"));
                String url = text(record.get("poster_url"));

                if (id != null && url != null
                        && url.startsWith("https://image.tmdb.org/")) {
                    result.put(id, url);
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("Could not read the poster CSV file.", e);
        }

        return result;
    }
}
