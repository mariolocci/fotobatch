import { useEffect, useMemo, useState } from "react";

const PAGE_SIZE = 12;
const SEARCH_PAGE = "search";
const INDEXING_PAGE = "indexing";
const TAG_EXPORT_PAGE = "tag-export";

function App() {
  const [activePage, setActivePage] = useState(SEARCH_PAGE);
  const [input, setInput] = useState("");
  const [query, setQuery] = useState("");
  const [syntax, setSyntax] = useState("metadata");
  const [page, setPage] = useState(0);
  const [items, setItems] = useState([]);
  const [hasNext, setHasNext] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [resourcePath, setResourcePath] = useState("");
  const [indexing, setIndexing] = useState(false);
  const [indexingError, setIndexingError] = useState("");
  const [indexingResult, setIndexingResult] = useState(null);
  const [exportLoading, setExportLoading] = useState(false);
  const [exportError, setExportError] = useState("");
  const [exportData, setExportData] = useState(null);
  const [importFile, setImportFile] = useState(null);
  const [importFormat, setImportFormat] = useState("csv");
  const [importing, setImporting] = useState(false);
  const [importError, setImportError] = useState("");
  const [importResult, setImportResult] = useState(null);
  const [facets, setFacets] = useState({ monthYears: [], localities: [], manualTags: [] });
  const [selectedMonthYear, setSelectedMonthYear] = useState("");
  const [selectedLocality, setSelectedLocality] = useState("");
  const [selectedManualTag, setSelectedManualTag] = useState("");
  const [selectedItem, setSelectedItem] = useState(null);
  const [tagInputs, setTagInputs] = useState({});
  const [taggingPath, setTaggingPath] = useState("");
  const [taggingError, setTaggingError] = useState("");
  const [taggingMessage, setTaggingMessage] = useState("");
  const [deleteError, setDeleteError] = useState("");
  const [deleteMessage, setDeleteMessage] = useState("");
  const [deletingPath, setDeletingPath] = useState("");
  const [downloadingPath, setDownloadingPath] = useState("");
  const [refreshVersion, setRefreshVersion] = useState(0);

  const canSearch = useMemo(() => input.trim().length > 0, [input]);

  useEffect(() => {
    let cancelled = false;

    async function loadConfig() {
      try {
        const response = await fetch("/api/indexing/config");
        if (!response.ok) {
          return;
        }
        const data = await response.json();
        if (!cancelled) {
          setResourcePath(data.resourcePath || "");
        }
      } catch {
        // Config fetch is best-effort.
      }
    }

    async function loadFacets() {
      try {
        const response = await fetch("/api/gallery/facets");
        if (!response.ok) {
          return;
        }
        const data = await response.json();
        if (!cancelled) {
          setFacets({
            monthYears: data.monthYears ?? [],
            localities: data.localities ?? [],
            manualTags: data.manualTags ?? []
          });
        }
      } catch {
        // Facets are best-effort.
      }
    }

    loadConfig();
    loadFacets();
    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    if (!query && !selectedMonthYear && !selectedLocality && !selectedManualTag) {
      return;
    }

    const controller = new AbortController();

    async function load() {
      setLoading(true);
      setError("");
      try {
        const params = new URLSearchParams({
          page: String(page),
          size: String(PAGE_SIZE),
          syntax
        });
        if (query) {
          params.set("q", query);
        }
        if (selectedMonthYear) {
          const [year, month] = selectedMonthYear.split("-");
          params.set("year", year);
          params.set("month", String(Number(month)));
        }
        if (selectedLocality) {
          params.set("locality", selectedLocality);
        }
        if (selectedManualTag) {
          params.set("tag", selectedManualTag);
        }

        const response = await fetch(`/api/gallery/search?${params.toString()}`, {
          signal: controller.signal
        });

        if (!response.ok) {
          throw new Error(`Search failed (${response.status})`);
        }

        const data = await response.json();
        setItems(data.items ?? []);
        setHasNext(Boolean(data.hasNext));
      } catch (e) {
        if (e.name !== "AbortError") {
          setError(e.message || "Unexpected error");
        }
      } finally {
        setLoading(false);
      }
    }

    load();

    return () => controller.abort();
  }, [query, page, syntax, selectedMonthYear, selectedLocality, selectedManualTag, refreshVersion]);

  useEffect(() => {
    function onKeyDown(event) {
      if (event.key === "Escape") {
        setSelectedItem(null);
      }
    }

    if (selectedItem) {
      window.addEventListener("keydown", onKeyDown);
      return () => window.removeEventListener("keydown", onKeyDown);
    }

    return undefined;
  }, [selectedItem]);

  useEffect(() => {
    if (activePage !== TAG_EXPORT_PAGE || exportData) {
      return;
    }
    void loadTagExportPreview();
  }, [activePage, exportData]);

  function onSubmit(event) {
    event.preventDefault();
    if (!canSearch) {
      return;
    }
    setPage(0);
    setSelectedMonthYear("");
    setSelectedLocality("");
    setSelectedManualTag("");
    setQuery(input.trim());
  }

  function onSelectMonthYear(value) {
    setPage(0);
    setSelectedLocality("");
    setSelectedManualTag("");
    setSelectedMonthYear(value);
    setInput("");
    setQuery("");
  }

  function onSelectLocality(value) {
    setPage(0);
    setSelectedMonthYear("");
    setSelectedManualTag("");
    setSelectedLocality(value);
    setInput("");
    setQuery("");
  }

  function onSelectManualTag(value) {
    setPage(0);
    setSelectedMonthYear("");
    setSelectedLocality("");
    setSelectedManualTag(value);
    setInput("");
    setQuery("");
  }

  function clearQuickFilters() {
    setPage(0);
    setSelectedMonthYear("");
    setSelectedLocality("");
    setSelectedManualTag("");
  }

  function onPrev() {
    setPage((value) => Math.max(0, value - 1));
  }

  function onNext() {
    if (hasNext) {
      setPage((value) => value + 1);
    }
  }

  function openPhotoModal(item) {
    setSelectedItem(item);
  }

  function closePhotoModal() {
    setSelectedItem(null);
  }

  function onTagInputChange(filePath, value) {
    setTagInputs((current) => ({
      ...current,
      [filePath]: value
    }));
  }

  async function reloadFacets() {
    try {
      const response = await fetch("/api/gallery/facets");
      if (!response.ok) {
        return;
      }
      const data = await response.json();
      setFacets({
        monthYears: data.monthYears ?? [],
        localities: data.localities ?? [],
        manualTags: data.manualTags ?? []
      });
    } catch {
      // Facets are best-effort.
    }
  }

  async function applyTag(item, endpoint, buildMessage) {
    const rawTag = (tagInputs[item.filePath] || "").trim();
    if (!rawTag) {
      return;
    }

    setTaggingError("");
    setTaggingMessage("");
    setTaggingPath(item.filePath);
    try {
      const response = await fetch(endpoint, {
        method: "POST",
        headers: {
          "Content-Type": "application/json"
        },
        body: JSON.stringify({
          path: item.filePath,
          tag: rawTag
        })
      });

      if (!response.ok) {
        throw new Error(`Tag non applicato (${response.status})`);
      }

      const data = await response.json();
      setTaggingMessage(buildMessage(data));
      setTagInputs((current) => ({
        ...current,
        [item.filePath]: ""
      }));
      await reloadFacets();
      setRefreshVersion((value) => value + 1);
    } catch (e) {
      setTaggingError(e.message || "Errore durante l'applicazione del tag");
    } finally {
      setTaggingPath("");
    }
  }

  async function onAddFolderTag(item) {
    await applyTag(item, "/api/gallery/tag", (data) =>
      `Tag '${data.tag}' applicato alla cartella (${data.folderPath}). Foto coinvolte: ${data.taggedFiles}.`
    );
  }

  async function onAddSingleTag(item) {
    await applyTag(item, "/api/gallery/tag/single", (data) =>
      data.updated
        ? `Tag '${data.tag}' applicato alla foto ${data.filePath}.`
        : `Tag '${data.tag}' gia presente sulla foto ${data.filePath}.`
    );
  }

  async function mutateTag(item, endpoint, payload, buildMessage) {
    setTaggingError("");
    setTaggingMessage("");
    setTaggingPath(item.filePath);
    try {
      const response = await fetch(endpoint, {
        method: "POST",
        headers: {
          "Content-Type": "application/json"
        },
        body: JSON.stringify(payload)
      });

      if (!response.ok) {
        throw new Error(`Operazione tag fallita (${response.status})`);
      }

      const data = await response.json();
      setTaggingMessage(buildMessage(data));
      await reloadFacets();
      setRefreshVersion((value) => value + 1);
    } catch (e) {
      setTaggingError(e.message || "Errore durante l'operazione sul tag");
    } finally {
      setTaggingPath("");
    }
  }

  async function onRemoveSingleTag(item, tag) {
    const confirmed = window.confirm(`Rimuovere il tag '${tag}' solo da questa foto?`);
    if (!confirmed) {
      return;
    }

    await mutateTag(
      item,
      "/api/gallery/tag/single/remove",
      { path: item.filePath, tag },
      (data) =>
        data.updated
          ? `Tag '${data.tag}' rimosso dalla foto ${data.filePath}.`
          : `Tag '${data.tag}' non presente sulla foto ${data.filePath}.`
    );
  }

  async function onRemoveFolderTag(item, tag) {
    const confirmed = window.confirm(`Rimuovere il tag '${tag}' da tutta la cartella della foto selezionata?`);
    if (!confirmed) {
      return;
    }

    await mutateTag(
      item,
      "/api/gallery/tag/remove",
      { path: item.filePath, tag },
      (data) => `Tag '${data.tag}' rimosso in ${data.updatedFiles} foto della cartella ${data.folderPath}.`
    );
  }

  async function onRenameSingleTag(item, tag) {
    const newTag = window.prompt(`Nuovo nome tag per la foto (tag corrente: '${tag}')`, tag);
    if (!newTag || !newTag.trim()) {
      return;
    }

    await mutateTag(
      item,
      "/api/gallery/tag/single/update",
      { path: item.filePath, tag, newTag: newTag.trim() },
      (data) =>
        data.updated
          ? `Tag '${data.oldTag}' rinominato in '${data.newTag}' sulla foto ${data.filePath}.`
          : `Tag '${data.oldTag}' non modificato sulla foto ${data.filePath}.`
    );
  }

  async function onRenameFolderTag(item, tag) {
    const newTag = window.prompt(`Nuovo nome tag per tutta la cartella (tag corrente: '${tag}')`, tag);
    if (!newTag || !newTag.trim()) {
      return;
    }

    await mutateTag(
      item,
      "/api/gallery/tag/update",
      { path: item.filePath, tag, newTag: newTag.trim() },
      (data) =>
        `Tag '${data.oldTag}' rinominato in '${data.newTag}' in ${data.updatedFiles} foto della cartella ${data.folderPath}.`
    );
  }

  async function onDeleteItem(item) {
    const confirmed = window.confirm(
      "Confermi eliminazione della foto selezionata? Se esistono versioni DNG/JPEG con lo stesso nome nella stessa cartella, verranno eliminate anche quelle."
    );
    if (!confirmed) {
      return;
    }

    setDeleteError("");
    setDeleteMessage("");
    setDeletingPath(item.filePath);
    try {
      const response = await fetch(`/api/gallery/photo?path=${encodeURIComponent(item.filePath)}`, {
        method: "DELETE"
      });
      if (!response.ok) {
        throw new Error(`Eliminazione fallita (${response.status})`);
      }

      const data = await response.json();
      setDeleteMessage(`Eliminate ${data.deletedFiles ?? 0} foto (${data.deletedMetadataEntries ?? 0} record indice).`);

      if (selectedItem?.filePath === item.filePath) {
        setSelectedItem(null);
      }

      setTagInputs((current) => {
        const next = { ...current };
        delete next[item.filePath];
        return next;
      });

      await reloadFacets();
      setRefreshVersion((value) => value + 1);
    } catch (e) {
      setDeleteError(e.message || "Errore durante l'eliminazione della foto");
    } finally {
      setDeletingPath("");
    }
  }

  async function onDownloadItem(item) {
    setError("");
    setDownloadingPath(item.filePath);
    try {
      const response = await fetch(buildOriginalDownloadApiUrl(item.filePath));
      if (!response.ok) {
        throw new Error(`Download fallito (${response.status})`);
      }

      const blob = await response.blob();
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement("a");
      const contentDisposition = response.headers.get("content-disposition") || "";
      const filenameMatch = contentDisposition.match(/filename="?([^";]+)"?/i);
      link.href = url;
      link.download = filenameMatch?.[1] || item.filePath.split("/").pop() || "photo";
      document.body.appendChild(link);
      link.click();
      link.remove();
      window.URL.revokeObjectURL(url);
    } catch (e) {
      setError(e.message || "Errore durante il download della foto");
    } finally {
      setDownloadingPath("");
    }
  }

  async function onStartIndexing() {
    setIndexing(true);
    setIndexingError("");
    try {
      const response = await fetch("/api/indexing/run", {
        method: "POST"
      });
      if (!response.ok) {
        throw new Error(`Indicizzazione fallita (${response.status})`);
      }
      const data = await response.json();
      setIndexingResult(data);
      const facetsResponse = await fetch("/api/gallery/facets");
      if (facetsResponse.ok) {
        const facetsData = await facetsResponse.json();
        setFacets({
          monthYears: facetsData.monthYears ?? [],
          localities: facetsData.localities ?? [],
          manualTags: facetsData.manualTags ?? []
        });
      }
    } catch (e) {
      setIndexingError(e.message || "Errore durante l'indicizzazione");
    } finally {
      setIndexing(false);
    }
  }

  async function loadTagExportPreview() {
    setExportLoading(true);
    setExportError("");
    try {
      const response = await fetch("/api/gallery/tag/export?format=json");
      if (!response.ok) {
        throw new Error(`Export non disponibile (${response.status})`);
      }
      const data = await response.json();
      setExportData(data);
    } catch (e) {
      setExportError(e.message || "Errore durante il caricamento export");
    } finally {
      setExportLoading(false);
    }
  }

  async function onDownloadTagExport(format) {
    setExportError("");
    try {
      const response = await fetch(`/api/gallery/tag/export?format=${encodeURIComponent(format)}`);
      if (!response.ok) {
        throw new Error(`Download export fallito (${response.status})`);
      }

      const blob = await response.blob();
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement("a");
      const contentDisposition = response.headers.get("content-disposition") || "";
      const filenameMatch = contentDisposition.match(/filename="?([^";]+)"?/i);
      link.href = url;
      link.download = filenameMatch?.[1] || `fotobatch-tags.${format}`;
      document.body.appendChild(link);
      link.click();
      link.remove();
      window.URL.revokeObjectURL(url);
    } catch (e) {
      setExportError(e.message || "Errore durante il download export");
    }
  }

  function onImportFileChange(event) {
    const file = event.target.files?.[0] || null;
    setImportFile(file);
    setImportError("");
    if (!file) {
      return;
    }
    const lowerName = file.name.toLowerCase();
    if (lowerName.endsWith(".json")) {
      setImportFormat("json");
    } else if (lowerName.endsWith(".csv")) {
      setImportFormat("csv");
    }
  }

  async function onImportTags() {
    if (!importFile) {
      setImportError("Seleziona un file CSV o JSON da importare");
      return;
    }

    setImporting(true);
    setImportError("");
    setImportResult(null);
    try {
      const body = await importFile.text();
      const contentType = importFormat === "json" ? "application/json" : "text/csv";
      const response = await fetch(`/api/gallery/tag/import?format=${encodeURIComponent(importFormat)}`, {
        method: "POST",
        headers: {
          "Content-Type": contentType
        },
        body
      });
      if (!response.ok) {
        throw new Error(`Import fallito (${response.status})`);
      }

      const data = await response.json();
      setImportResult(data);
      await reloadFacets();
      await loadTagExportPreview();
      setRefreshVersion((value) => value + 1);
    } catch (e) {
      setImportError(e.message || "Errore durante l'import dei tag");
    } finally {
      setImporting(false);
    }
  }

  function formatShotDate(raw) {
    if (!raw) {
      return "N/D";
    }
    const exifMatch = raw.match(/^(\d{4})[:\/-](\d{2})[:\/-](\d{2})/);
    if (exifMatch) {
      const [, y, m, d] = exifMatch;
      return `${d}/${m}/${y}`;
    }
    return raw;
  }

  function formatMonthYearKey(value) {
    const parts = value.split("-");
    if (parts.length !== 2) {
      return value;
    }
    return `${parts[1]}/${parts[0]}`;
  }

  function buildPhotoApiUrl(filePath) {
    return `/api/gallery/photo?path=${encodeURIComponent(filePath)}`;
  }

  function buildOriginalDownloadApiUrl(filePath) {
    return `/api/gallery/photo/original?path=${encodeURIComponent(filePath)}`;
  }

  function buildThumbnailApiUrl(filePath) {
    return `/api/gallery/thumbnail?path=${encodeURIComponent(filePath)}`;
  }

  return (
    <main className="app">
      <nav className="top-nav">
        <button
          type="button"
          className={activePage === SEARCH_PAGE ? "tab active" : "tab"}
          onClick={() => setActivePage(SEARCH_PAGE)}
        >
          Ricerca
        </button>
        <button
          type="button"
          className={activePage === INDEXING_PAGE ? "tab active" : "tab"}
          onClick={() => setActivePage(INDEXING_PAGE)}
        >
          Indicizzazione
        </button>
        <button
          type="button"
          className={activePage === TAG_EXPORT_PAGE ? "tab active" : "tab"}
          onClick={() => setActivePage(TAG_EXPORT_PAGE)}
        >
          Gestione tag
        </button>
      </nav>

      {activePage === SEARCH_PAGE && (
        <>
      <section className={query || selectedMonthYear || selectedLocality || selectedManualTag ? "search-box compact" : "search-box"}>
        <h1>FotoBatch Search</h1>
        <form onSubmit={onSubmit}>
          <input
            value={input}
            onChange={(event) => setInput(event.target.value)}
            placeholder="Cerca metadati, macchina fotografica, localita..."
            aria-label="search"
          />
          <div className="search-actions">
            <select value={syntax} onChange={(event) => setSyntax(event.target.value)}>
              <option value="metadata">Ricerca naturale</option>
              <option value="lucene">Sintassi Lucene</option>
            </select>
            <button type="submit" disabled={!canSearch || loading}>
              Cerca
            </button>
          </div>
        </form>
      </section>

      {(query || selectedMonthYear || selectedLocality || selectedManualTag) && (
        <section className="results-layout">
          <section className="results">
          <header>
            <p>
              {query && <>Query: <strong>{query}</strong></>}
              {!query && selectedMonthYear && <>Filtro data: <strong>{formatMonthYearKey(selectedMonthYear)}</strong></>}
              {!query && selectedLocality && <>Filtro localita: <strong>{selectedLocality}</strong></>}
              {!query && selectedManualTag && <>Filtro tag: <strong>{selectedManualTag}</strong></>}
              {" - "}Pagina {page + 1}
            </p>
          </header>

          {loading && <p className="hint">Ricerca in corso...</p>}
          {error && <p className="error">{error}</p>}
          {!loading && !error && items.length === 0 && <p className="hint">Nessun risultato</p>}
          {taggingError && <p className="error">{taggingError}</p>}
          {taggingMessage && <p className="hint">{taggingMessage}</p>}
          {deleteError && <p className="error">{deleteError}</p>}
          {deleteMessage && <p className="hint">{deleteMessage}</p>}

          <ul>
            {items.map((item) => (
              <li key={item.filePath}>
                <button
                  type="button"
                  className="thumb-button"
                  onClick={() => openPhotoModal(item)}
                  title="Apri anteprima foto"
                >
                  <img
                    src={buildThumbnailApiUrl(item.filePath)}
                    alt={item.title}
                    loading="lazy"
                    onError={(event) => {
                      event.currentTarget.src =
                        "data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='280' height='180'%3E%3Crect width='100%25' height='100%25' fill='%23ececec'/%3E%3Ctext x='50%25' y='50%25' dominant-baseline='middle' text-anchor='middle' fill='%23666' font-size='14'%3ENo preview%3C/text%3E%3C/svg%3E";
                    }}
                  />
                </button>
                <div className="result-content">
                  <h3>{item.title}</h3>
                  <div className="meta-grid">
                    <p><strong>Data:</strong> {formatShotDate(item.shotDate)}</p>
                    <p><strong>Fotocamera:</strong> {item.camera || "N/D"}</p>
                    <p><strong>Risoluzione:</strong> {item.resolution || "N/D"}</p>
                    <p><strong>Formato:</strong> {(item.format || "N/D").toUpperCase()}</p>
                    <p><strong>Dimensione:</strong> {item.fileSize || "N/D"}</p>
                  </div>
                  <p className="path">{item.filePath}</p>
                  {Array.isArray(item.tags) && item.tags.length > 0 && (
                    <section className="tag-section">
                      <p><strong>Tag:</strong> {item.tags.join(", ")}</p>
                      <div className="tag-actions-inline">
                        {item.tags.flatMap((tag, index) => {
                          const disabled = taggingPath === item.filePath;
                          const tagLabel = <span className="tag-name">{tag}</span>;
                          return [
                            <a
                              key={`${item.filePath}-${tag}-folder-remove`}
                              href="#"
                              className={disabled ? "tag-link disabled" : "tag-link"}
                              aria-disabled={disabled}
                              onClick={(event) => {
                                event.preventDefault();
                                if (disabled) {
                                  return;
                                }
                                void onRemoveFolderTag(item, tag);
                              }}
                            >
                              rimuovi {tagLabel} cartella
                            </a>,
                            <a
                              key={`${item.filePath}-${tag}-single-rename`}
                              href="#"
                              className={disabled ? "tag-link disabled" : "tag-link"}
                              aria-disabled={disabled}
                              onClick={(event) => {
                                event.preventDefault();
                                if (disabled) {
                                  return;
                                }
                                void onRenameSingleTag(item, tag);
                              }}
                            >
                              modifica {tagLabel} foto
                            </a>,
                            <a
                              key={`${item.filePath}-${tag}-folder-rename`}
                              href="#"
                              className={disabled ? "tag-link disabled" : "tag-link"}
                              aria-disabled={disabled}
                              onClick={(event) => {
                                event.preventDefault();
                                if (disabled) {
                                  return;
                                }
                                void onRenameFolderTag(item, tag);
                              }}
                            >
                              modifica {tagLabel} cartella
                            </a>,
                            index < item.tags.length - 1 ? <span key={`${item.filePath}-${tag}-sep`} className="tag-pipe">|</span> : null
                          ];
                        })}
                      </div>
                    </section>
                  )}
                  <section className="tag-add-section">
                    <input
                      className="tag-input"
                      value={tagInputs[item.filePath] || ""}
                      onChange={(event) => onTagInputChange(item.filePath, event.target.value)}
                      placeholder="Aggiungi tag (es. compleanno giacomo)"
                      aria-label={`tag-${item.filePath}`}
                    />
                    <div className="search-actions">
                      <button
                        type="button"
                        onClick={() => onAddFolderTag(item)}
                        disabled={taggingPath === item.filePath || !(tagInputs[item.filePath] || "").trim()}
                      >
                        {taggingPath === item.filePath ? "Tag in corso..." : "Aggiungi tag cartella"}
                      </button>
                      <button
                        type="button"
                        onClick={() => onAddSingleTag(item)}
                        disabled={taggingPath === item.filePath || !(tagInputs[item.filePath] || "").trim()}
                      >
                        {taggingPath === item.filePath ? "Tag in corso..." : "Aggiungi tag foto"}
                      </button>
                    </div>
                  </section>
                  <section className="file-actions-section">
                    <div className="search-actions">
                      <button
                        type="button"
                        className="danger-button"
                        onClick={() => onDeleteItem(item)}
                        disabled={deletingPath === item.filePath}
                      >
                        {deletingPath === item.filePath ? "Eliminazione..." : "Elimina foto"}
                      </button>
                      <button
                        type="button"
                        onClick={() => onDownloadItem(item)}
                        disabled={downloadingPath === item.filePath}
                      >
                        {downloadingPath === item.filePath ? "Download..." : "Scarica file"}
                      </button>
                    </div>
                  </section>
                  {Array.isArray(item.duplicatePaths) && item.duplicatePaths.length > 0 && (
                    <details>
                      <summary>Duplicati ({item.duplicatePaths.length})</summary>
                      <ul>
                        {item.duplicatePaths.map((duplicatePath) => (
                          <li key={duplicatePath} className="path">{duplicatePath}</li>
                        ))}
                      </ul>
                    </details>
                  )}
                  <details>
                    <summary>Metadati completi</summary>
                    <pre>{item.description}</pre>
                  </details>
                </div>
              </li>
            ))}
          </ul>

          <footer className="pager">
            <button type="button" onClick={onPrev} disabled={page === 0 || loading}>
              Precedente
            </button>
            <button type="button" onClick={onNext} disabled={!hasNext || loading}>
              Successiva
            </button>
          </footer>
          </section>

          <aside className="facet-sidebar">
            <div className="facet-header">
              <h3>Filtri rapidi</h3>
              <button type="button" className="link-button" onClick={clearQuickFilters}>
                Reset
              </button>
            </div>

            <section className="facet-group">
              <h4>Date (mese/anno)</h4>
              <ul>
                {facets.monthYears.map((facet) => (
                  <li key={facet.key}>
                    <button
                      type="button"
                      className={selectedMonthYear === facet.key ? "facet active" : "facet"}
                      onClick={() => onSelectMonthYear(facet.key)}
                    >
                      {facet.label} <span>({facet.count})</span>
                    </button>
                  </li>
                ))}
              </ul>
            </section>

            <section className="facet-group">
              <h4>Localita</h4>
              <ul>
                {facets.localities.map((facet) => (
                  <li key={facet.key}>
                    <button
                      type="button"
                      className={selectedLocality === facet.key ? "facet active" : "facet"}
                      onClick={() => onSelectLocality(facet.key)}
                    >
                      {facet.label} <span>({facet.count})</span>
                    </button>
                  </li>
                ))}
              </ul>
            </section>

            <section className="facet-group">
              <h4>Tag manuali</h4>
              <ul>
                {facets.manualTags.map((facet) => (
                  <li key={facet.key}>
                    <button
                      type="button"
                      className={selectedManualTag === facet.key ? "facet active" : "facet"}
                      onClick={() => onSelectManualTag(facet.key)}
                    >
                      {facet.label} <span>({facet.count})</span>
                    </button>
                  </li>
                ))}
              </ul>
            </section>
          </aside>
        </section>
      )}
        </>
      )}

      {activePage === INDEXING_PAGE && (
        <section className="indexing-panel">
          <h2>Avvio Indicizzazione</h2>
          <p>
            I percorsi vengono letti dal file nelle resources:
            <code>{resourcePath || " indexing-paths.txt"}</code>
          </p>
          <button type="button" onClick={onStartIndexing} disabled={indexing}>
            {indexing ? "Indicizzazione in corso..." : "Avvia indicizzazione"}
          </button>

          {indexingError && <p className="error">{indexingError}</p>}

          {indexingResult && (
            <div className="indexing-result">
              <p>
                <strong>Resource:</strong> {indexingResult.resourcePath}
              </p>
              <p>
                <strong>Indicizzati:</strong> {indexingResult.indexedFiles}
              </p>
              <p>
                <strong>Falliti:</strong> {indexingResult.failedFiles}
              </p>
              <p>
                <strong>Root mancanti:</strong> {indexingResult.missingRoots}
              </p>
            </div>
          )}
        </section>
      )}

      {activePage === TAG_EXPORT_PAGE && (
        <section className="indexing-panel">
          <h2>Gestione tag</h2>
          <p>Importa o esporta i tag manuali associati alle foto in CSV o JSON.</p>

          <h3>Import tag</h3>
          <div className="search-actions">
            <input className="file-input-inline" type="file" accept=".csv,.json,text/csv,application/json" onChange={onImportFileChange} />
            <select value={importFormat} onChange={(event) => setImportFormat(event.target.value)}>
              <option value="csv">CSV</option>
              <option value="json">JSON</option>
            </select>
            <button type="button" onClick={onImportTags} disabled={importing || !importFile}>
              {importing ? "Import in corso..." : "Importa tag"}
            </button>
          </div>

          {importError && <p className="error">{importError}</p>}
          {importResult && (
            <div className="indexing-result">
              <p><strong>Foto trovate:</strong> {importResult.taggedPhotos ?? 0}</p>
              <p><strong>Assegnazioni processate:</strong> {importResult.processedAssignments ?? 0}</p>
              <p><strong>Assegnazioni aggiornate:</strong> {importResult.updatedAssignments ?? 0}</p>
              <p><strong>Assegnazioni saltate:</strong> {importResult.skippedAssignments ?? 0}</p>
              <p><strong>Foto mancanti:</strong> {importResult.missingPhotos ?? 0}</p>
            </div>
          )}

          <h3>Export tag</h3>
          <div className="search-actions">
            <button type="button" onClick={loadTagExportPreview} disabled={exportLoading}>
              {exportLoading ? "Aggiornamento..." : "Aggiorna elenco"}
            </button>
            <button type="button" onClick={() => onDownloadTagExport("csv")}>
              Scarica CSV
            </button>
            <button type="button" onClick={() => onDownloadTagExport("json")}>
              Scarica JSON
            </button>
          </div>

          {exportError && <p className="error">{exportError}</p>}

          {exportData && (
            <div className="indexing-result">
              <p><strong>Export UTC:</strong> {exportData.exportedAt || "N/D"}</p>
              <p><strong>Foto taggate:</strong> {exportData.taggedPhotos ?? 0}</p>
              <p><strong>Assegnazioni tag:</strong> {exportData.tagAssignments ?? 0}</p>
              <details>
                <summary>Anteprima file/tag ({exportData.items?.length || 0})</summary>
                <ul className="export-list">
                  {(exportData.items || []).map((item) => (
                    <li key={item.filePath}>
                      <p className="path">{item.filePath}</p>
                      <p><strong>Tag:</strong> {Array.isArray(item.tags) ? item.tags.join(", ") : ""}</p>
                    </li>
                  ))}
                </ul>
              </details>
            </div>
          )}
        </section>
      )}

      {selectedItem && (
        <div className="photo-modal-overlay" onClick={closePhotoModal} role="presentation">
          <section
            className="photo-modal"
            role="dialog"
            aria-modal="true"
            aria-label="Anteprima foto"
            onClick={(event) => event.stopPropagation()}
          >
            <button type="button" className="photo-modal-close" onClick={closePhotoModal}>
              Chiudi
            </button>
            <img
              className="photo-modal-image"
              src={buildPhotoApiUrl(selectedItem.filePath)}
              alt={selectedItem.title}
            />
            <p className="photo-modal-title">{selectedItem.title}</p>
          </section>
        </div>
      )}
    </main>
  );
}

export default App;
