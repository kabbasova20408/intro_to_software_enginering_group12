
# CineMatch – Use Case Specifications

## 1. Introduction

This document describes the main use cases of the CineMatch application. It identifies the actors who interact with the system and explains the normal and alternative flows for the application's core functionality.

## 2. Actors

- **Visitor:** A user who accesses CineMatch without signing in. A visitor can browse and search the movie catalogue and view movie details and similar movies.
- **Registered User:** An authenticated user who can use visitor functionality and additionally rate movies, receive personalized recommendations, and manage personal movie lists.

## 3. Use Case Overview

| Use Case ID | Use Case Name | Primary Actor |
|---|---|---|
| UC-01 | Discover and Search Movies | Visitor / Registered User |
| UC-02 | Rate Movies and Receive Recommendations | Registered User |
| UC-03 | Manage Personal Movie Lists | Registered User |
| UC-04 | View Similar Movies | Visitor / Registered User |

## 4. Use Case Specifications

### UC-01: Discover and Search Movies

| Field | Description |
|---|---|
| **Use Case ID** | UC-01 |
| **Use Case Name** | Discover and Search Movies |
| **Primary Actor** | Visitor / Registered User |
| **Goal** | Find movies by searching for a title and filtering the available movie catalogue. |
| **Preconditions** | The CineMatch application is accessible, and the movie catalogue is available. |
| **Trigger** | The user opens the movie catalogue or enters a search query. |

**Main Success Scenario**

1. The user opens the CineMatch application.
2. The system displays the movie catalogue.
3. The user enters a movie title or part of a title in the search field.
4. The user optionally selects a release year.
5. The user submits the search request.
6. The system retrieves movies matching the provided search criteria.
7. The system displays the matching movies.
8. The user selects a movie.
9. The system displays the selected movie's details.

**Alternative / Exception Flows**

- **A1 – No matching movies:** If no movies match the search criteria, the system displays a "No movies found" message.
- **A2 – Empty search:** If the user submits an empty search query without additional filters, the system displays the available movie catalogue.
- **A3 – Invalid year:** If the user enters an invalid year, the system rejects or ignores the invalid filter and informs the user.
- **A4 – Catalogue unavailable:** If the movie catalogue cannot be retrieved, the system displays an error message.

**Postconditions**

- The user can view the matching movie results or the details of a selected movie.
- No user data is modified.

---

### UC-02: Rate Movies and Receive Recommendations

| Field | Description |
|---|---|
| **Use Case ID** | UC-02 |
| **Use Case Name** | Rate Movies and Receive Recommendations |
| **Primary Actor** | Registered User |
| **Goal** | Rate movies and receive personalized movie recommendations based on the user's preferences. |
| **Preconditions** | The user is registered and authenticated. The movie catalogue is available. |
| **Trigger** | The user submits a movie rating or opens the recommendations section. |

**Main Success Scenario**

1. The user logs into the CineMatch application.
2. The user opens a movie's details page.
3. The system displays the movie information and rating controls.
4. The user selects a rating from 1 to 5.
5. The user submits the rating.
6. The system validates the rating.
7. The system saves the rating associated with the user and the selected movie.
8. The user navigates to the recommendations section.
9. The system retrieves the user's rating history and available preference data.
10. The recommendation engine processes the available preference data.
11. The system generates personalized movie recommendations.
12. The system displays the recommended movies to the user.

**Alternative / Exception Flows**

- **A1 – User is not authenticated:** If a visitor attempts to rate a movie, the system requests authentication.
- **A2 – Invalid rating:** If the submitted rating is outside the allowed range of 1–5, the system rejects the rating and displays a validation message.
- **A3 – Rating already exists:** If the user has already rated the movie, the system updates the existing rating instead of creating a duplicate.
- **A4 – No rating history:** If the user has not rated any movies, the system displays an appropriate fallback response, if supported.
- **A5 – Recommendation service unavailable:** If the recommendation service is unavailable, the system displays an appropriate error or fallback response.
- **A6 – AI explanation unavailable:** If the AI explanation service fails, the system still displays the recommendations without AI-generated explanations, if the recommendation results are available.

**Postconditions**

- The user's rating is saved or updated.
- The user's available preference data can be used for recommendation generation.
- The system displays personalized recommendations or an appropriate fallback response.

---

### UC-03: Manage Personal Movie Lists

| Field | Description |
|---|---|
| **Use Case ID** | UC-03 |
| **Use Case Name** | Manage Personal Movie Lists |
| **Primary Actor** | Registered User |
| **Goal** | Create and manage personal movie lists and organize movies according to the user's preferences. |
| **Preconditions** | The user is registered and authenticated. |
| **Trigger** | The user opens the My Lists section. |

**Main Success Scenario**

1. The user logs into the CineMatch application.
2. The user opens the My Lists section.
3. The system displays the user's existing movie lists.
4. The user selects the option to create a new list.
5. The system requests a list name and visibility setting.
6. The user enters the list name and selects whether the list should be public or private.
7. The user submits the list creation request.
8. The system validates the provided information.
9. The system creates the new list and associates it with the user.
10. The user opens the newly created list.
11. The user searches for a movie and selects the option to add it to the list.
12. The system adds the selected movie to the list.
13. The system updates and displays the list contents.

**Alternative / Exception Flows**

- **A1 – User is not authenticated:** If a visitor attempts to access personal lists, the system requests authentication.
- **A2 – Empty list name:** If the user submits a list without a valid name, the system displays a validation message.
- **A3 – Duplicate movie:** If the selected movie already exists in the list, the system prevents duplicate insertion and informs the user.
- **A4 – Remove movie:** The user selects a movie and chooses the remove option. The system removes the movie from the list.
- **A5 – Edit list:** The user changes the list name or visibility setting. The system validates and saves the updated information.
- **A6 – Unauthorized access:** If another user attempts to access a private list, the system denies access.
- **A7 – Delete list:** The owner selects the delete option. The system asks for confirmation and deletes the selected list.

**Postconditions**

- The user's movie list is created or updated.
- The list contains the selected movies.
- The list's visibility setting is saved.
- Private lists remain accessible only according to the application's access-control rules.

---

### UC-04: View Similar Movies

| Field | Description |
|---|---|
| **Use Case ID** | UC-04 |
| **Use Case Name** | View Similar Movies |
| **Primary Actor** | Visitor / Registered User |
| **Goal** | Discover movies similar to a selected movie based on movie characteristics. |
| **Preconditions** | The selected movie exists in the catalogue, and the recommendation service is available. |
| **Trigger** | The user opens a movie's details page and requests similar movies. |

**Main Success Scenario**

1. The user opens the CineMatch application.
2. The user browses or searches the movie catalogue.
3. The user selects a movie.
4. The system displays the movie details.
5. The user selects the Similar Movies option.
6. The system sends a request to the recommendation service using the selected movie's ID.
7. The recommendation engine analyzes the selected movie's characteristics, such as genres and available textual information.
8. The system retrieves movies with similar characteristics.
9. The system displays the similar movies.
10. The user selects one of the recommended movies.
11. The system displays the selected movie's details.

**Alternative / Exception Flows**

- **A1 – Movie not found:** If the selected movie does not exist, the system displays a not-found message.
- **A2 – No similar movies:** If no similar movies are available, the system informs the user that no results were found.
- **A3 – Recommendation service unavailable:** If the recommendation service cannot process the request, the system displays an appropriate error message.
- **A4 – Invalid movie ID:** If the request contains an invalid movie ID, the system rejects the request.

**Postconditions**

- The user views similar movie recommendations or an appropriate message.
- No user data is modified.

---

## 5. Notes on Implementation Alignment

The use cases should describe functionality that is actually implemented and demonstrable. Before final submission, verify the following points against the current code:

1. **Genre filtering:** The catalogue interface should expose a genre filter if genre filtering is claimed as a user-facing capability. The previous code review found that the backend supports a genre parameter, but the catalogue page did not expose a genre filter.
2. **List-based recommendations:** The recommendation endpoint currently uses ratings as input. Do not claim that personal lists affect personalized recommendations unless this functionality is implemented.
3. **Fallback recommendations:** Confirm that the no-rating fallback is implemented and demonstrable before presenting it as guaranteed behaviour.
4. **List operations:** Verify that create, rename, visibility changes, add, remove, and delete operations are supported by the UI and backend.
5. **Error handling:** Confirm that the described error messages and fallback flows are implemented.

Only retain claims that match the final submitted version of the application.
