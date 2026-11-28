import { useEffect, useRef, useState } from "react";
import { Download } from "lucide-react";

export default function ExportButton({
  name,
  data,
  children,
  disabled = false,
}) {
  const [exported, setExported] = useState(null);
  const [message, setMessage] = useState("");
  const dialog = useRef(null);
  useEffect(() => {
    if (!exported) return;
    dialog.current.showModal();
    return () => URL.revokeObjectURL(exported.url);
  }, [exported]);
  function open() {
    const text = JSON.stringify(data, null, 2);
    setMessage("");
    setExported({
      text,
      url: URL.createObjectURL(new Blob([text], { type: "application/json" })),
      count: Array.isArray(data) ? data.length : null,
    });
  }
  function close() {
    dialog.current?.close();
    setExported(null);
  }
  return (
    <>
      <button className="small-button" disabled={disabled} onClick={open}>
        <Download size={14} />
        {children}
      </button>
      {exported && (
        <dialog
          ref={dialog}
          className="export-dialog"
          onCancel={() => setExported(null)}
          aria-labelledby="export-title"
        >
          <h2 id="export-title">Your export is ready</h2>
          <p>
            {name}
            {exported.count != null ? ` · ${exported.count} records` : ""}
          </p>
          <pre tabIndex={0} aria-label="Export preview">
            {exported.text}
          </pre>
          <div className="inline-form">
            <a className="primary" href={exported.url} download={name}>
              Download JSON
            </a>
            <button
              className="small-button"
              onClick={async () => {
                try {
                  await navigator.clipboard.writeText(exported.text);
                  setMessage("Copied to clipboard.");
                } catch {
                  setMessage(
                    "Clipboard access is unavailable. Select and copy the preview text.",
                  );
                }
              }}
            >
              Copy JSON
            </button>
            <button className="small-button" onClick={close}>
              Close export
            </button>
          </div>
          {message && <p role="status">{message}</p>}
        </dialog>
      )}
    </>
  );
}
