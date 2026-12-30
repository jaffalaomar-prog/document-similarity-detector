# Document Similarity Detector

Compare a set of texts, see which ones overlap, and read the matching passages side by side. It is written in plain Java, with the hash table, merge sort and binary search tree built from scratch.

**[Try the live demo](https://jaffalaomar-prog.github.io/document-similarity-detector/)** with the sample documents. There is nothing to install.

![Comparing two document fingerprints, then jumping between their matching passages](images/demo.gif)

## Run it

You need Java 17 or newer (a JDK). There is nothing else to install.

```sh
./run.sh        # macOS and Linux
run.bat         # Windows
```

This opens http://localhost:8080 with 15 sample documents. Drop in your own `.txt` files to compare them. Your files stay on your computer and are never saved.

There are two console modes as well:

```sh
./run.sh report samples    # print the most similar pairs in a folder
./run.sh chat              # talk to PlagiarBot, a small console assistant
```

If port 8080 is taken, choose another with `./run.sh web 8090`.

## What you can do

- **Compare fingerprints.** Each document is drawn as one line that winds from its first word to its last. Shared passages are highlighted, and selecting one opens it in the text.
- **Spot copies on the grid.** The darker the square, the more similar the pair (in dark mode, the brighter).
- **Switch to the links view** to see groups of documents joined by the pairs that pass the threshold.
- **Read a pair side by side.** Shared passages are highlighted, and ribbons join each one to its match. Select a passage to find it in the other document, or step through them with the arrows.
- **Set the threshold** for which pairs are listed, search the list by document name, and export it as CSV.
- **Change the phrase length.** Longer phrases ignore coincidences, and shorter ones catch more rewording.

![The full page](images/overview.png)

## How it works

| Step | What happens | Code |
|---|---|---|
| 1. Read | Load every `.txt` file | `DocumentLoader` |
| 2. Clean | Lowercase, then drop punctuation, digits and common English words | `TextPreprocessor` |
| 3. Fingerprint | Hash every run of *k* words (2 by default) with DJB2 | `Document`, `HashTable` |
| 4. Compare | Score each pair with Jaccard similarity: shared phrases / all unique phrases | `Analysis` |
| 5. Rank | Merge sort, highest score first | `MergeSort` |
| 6. Filter | Find pairs above the threshold in a binary search tree | `SimilarityTree` |
| 7. Show | Web page, console report and chatbot | `WebServer`, `Report`, `Chatbot` |

For *D* documents with *F* unique phrases each, comparing every pair takes O(D² × F) on average, and ranking the *P* pairs takes O(P log P).

| Score | Label |
|---|---|
| 85% or more | Near duplicate |
| 70–84% | High |
| 40–69% | Moderate |
| Under 40% | Low |

## Limits

- It matches wording, not meaning, so a careful paraphrase or a translation can score low.
- A high score is a reason to read the passages, not proof of plagiarism.
- It only compares the documents you give it. It does not search the web.
- It reads `.txt` files only. The list of common words it ignores is English.
- Every pair is compared, so the web page accepts up to 200 documents at a time.

## Tests

```sh
./test.sh
```

## Online demo

The `docs` folder holds a version of the page that runs without Java, using saved results for the samples. After changing the page or the samples, rebuild it with `./demo.sh`.

## Credits

This began as a team project for CSC310 (Algorithms and Data Structures) at the Lebanese American University.

| Member | Original work |
|---|---|
| Dani Makarem | File reading and text preprocessing |
| Leen Moghrabi | Hash table, shingling and fingerprinting |
| Omar Jaffala | Similarity engine and chatbot |
| Sana Bitar | Merge sort and main program flow |
| Tala Daouk | Binary search tree and report output |

The web interface, passage highlighting and tests were added afterwards, with help from Claude.

The bundled fonts, Hanken Grotesk and Literata, use the SIL Open Font License (see `src/web/fonts/LICENSES.txt`).
