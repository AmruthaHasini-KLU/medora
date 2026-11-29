import { useEffect, useState } from "react";

const EMPTY_RESOURCE = [];

export default function useResource(loader, fallback = EMPTY_RESOURCE) {
  const [data, setData] = useState([]);
  const [loading, setLoading] = useState(true);
  const [warning, setWarning] = useState("");

  useEffect(() => {
    let active = true;
    const load = () => {
      setLoading(true);
      Promise.resolve()
        .then(loader)
        .then((result) => {
        if (active) {
          setData(result);
          setWarning("");
        }
        })
        .catch((error) => {
        if (active) {
          setData(fallback);
          setWarning(error.message || "Could not load this resource.");
        }
        })
        .finally(() => {
        if (active) setLoading(false);
      });
    };
    load();
    const refresh = () => load();
    window.addEventListener("medora:data-updated", refresh);
    window.addEventListener("storage", refresh);
    return () => {
      active = false;
      window.removeEventListener("medora:data-updated", refresh);
      window.removeEventListener("storage", refresh);
    };
  }, [loader, fallback]);

  return { data, setData, loading, warning, setWarning };
}
