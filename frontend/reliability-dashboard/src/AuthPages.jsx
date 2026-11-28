import { useEffect, useRef, useState } from "react";
import { authRoute, consoles, isAuthPath } from "./authRoutes";
import ReliabilityMark from "./components/ReliabilityMark";
import {
  Activity,
  ArrowRight,
  CheckCircle2,
  Eye,
  EyeOff,
  Layers,
  LockKeyhole,
  ShieldCheck,
  Code2,
  ArrowLeft,
} from "lucide-react";

export default function AuthPages({ api, onLogin }) {
  const [screen, setScreen] = useState(() =>
    authRoute(window.location.pathname),
  );
  const { signup, console: selectedConsole } = screen;
  const requestVersion = useRef(0);
  const destination = useRef(
    isAuthPath(window.location.pathname)
      ? null
      : window.location.pathname + window.location.search,
  );
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [confirm, setConfirm] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");

  useEffect(() => {
    const sync = () => {
      requestVersion.current++;
      setBusy(false);
      setScreen(authRoute(window.location.pathname));
      setPassword("");
      setConfirm("");
      setError("");
      setSuccess("");
      setShowPassword(false);
    };
    window.addEventListener("popstate", sync);
    return () => {
      requestVersion.current++;
      window.removeEventListener("popstate", sync);
    };
  }, []);
  useEffect(() => {
    document.title = `${signup ? "Sign up" : selectedConsole ? `${selectedConsole.label} sign in` : "Choose your console"} — Stratum`;
    return () => {
      document.title = "Stratum — Cloud Reliability";
    };
  }, [signup, selectedConsole]);

  function navigate(next, message = "") {
    requestVersion.current++;
    window.history.pushState({}, "", next);
    setScreen(authRoute(next));
    setBusy(false);
    setPassword("");
    setConfirm("");
    setShowPassword(false);
    setError("");
    setSuccess(message);
  }

  function follow(event, path) {
    if (event.metaKey || event.ctrlKey || event.shiftKey || event.altKey)
      return;
    event.preventDefault();
    if (!busy) navigate(path);
  }

  async function submit(event) {
    event.preventDefault();
    if (busy || (!signup && !selectedConsole)) return;
    setError("");
    setSuccess("");
    if (signup && password !== confirm) {
      setError("Your passwords do not match. Please enter them again.");
      return;
    }
    if (
      signup &&
      (password.length < 12 || new TextEncoder().encode(password).length > 72)
    ) {
      setError(
        "Use at least 12 characters and no more than 72 UTF-8 bytes for your password.",
      );
      return;
    }
    setBusy(true);
    const version = ++requestVersion.current;
    try {
      const credentials = { email: email.trim(), password };
      if (signup) {
        await api.post("/auth/register", credentials);
        if (version !== requestVersion.current) return;
        navigate(
          "/signin/developer",
          "Your developer account is ready. Sign in with your email and password.",
        );
      } else {
        const { data } = await api.post("/auth/login", {
          ...credentials,
          consoleRole: selectedConsole.role,
        });
        if (version !== requestVersion.current) return;
        if (data.user.role !== selectedConsole.role) {
          setError("Choose the sign-in console for your assigned role.");
          return;
        }
        sessionStorage.setItem("token", data.accessToken);
        if (destination.current)
          window.history.replaceState({}, "", destination.current);
        onLogin(data.user);
      }
    } catch (failure) {
      if (version !== requestVersion.current) return;
      setError(
        failure.response?.data?.detail ||
          "Unable to connect. Please try again in a moment.",
      );
    } finally {
      if (version === requestVersion.current) setBusy(false);
    }
  }

  return (
    <div className={`login console-${selectedConsole?.slug || "welcome"}`}>
      <section className="login-story">
        <div className="logo">
          <span>
            <Layers size={23} />
          </span>
          stratum<span className="logo-dot">®</span>
        </div>
        <div className="hero-content">
          <span className="eyebrow">
            {selectedConsole
              ? `${selectedConsole.label.toUpperCase()} CONSOLE`
              : "CLOUD RELIABILITY, EXPLAINED."}
          </span>
          <h1>
            {signup ? (
              <>
                Your services.
                <br />
                Your perspective.
              </>
            ) : selectedConsole ? (
              <span className="console-headline">{selectedConsole.title}</span>
            ) : (
              <>
                Know your limits.
                <br />
                Protect your uptime.
              </>
            )}
          </h1>
          <p>
            {selectedConsole?.description ||
              "One place to understand service health, review reliability objectives, and investigate what needs attention."}
          </p>
          <ReliabilityMark />
        </div>
        <small>JAVA + OBSERVABILITY + SITE RELIABILITY ENGINEERING</small>
      </section>
      <section className="login-form" aria-labelledby="auth-title">
        {(signup || selectedConsole) && (
          <a
            className="console-back"
            href="/signin"
            aria-disabled={busy}
            onClick={(event) => follow(event, "/signin")}
          >
            <ArrowLeft size={16} /> All sign-in consoles
          </a>
        )}
        <span className="eyebrow">
          {signup
            ? "YOUR OWN RELIABILITY WORKSPACE"
            : selectedConsole
              ? "WELCOME BACK"
              : "YOUR WORKSPACE STARTS HERE"}
        </span>
        <h2 id="auth-title">
          {signup
            ? "Create your developer account"
            : selectedConsole
              ? `${selectedConsole.label} sign in`
              : "Choose your console"}
        </h2>
        <p>
          {signup
            ? "Choose your email and password to get started."
            : selectedConsole
              ? `Use your ${selectedConsole.label} account email and password.`
              : "Select your assigned role to open its sign-in console."}
        </p>
        {success && (
          <div className="auth-success" role="status">
            <CheckCircle2 size={18} />
            <span>{success}</span>
          </div>
        )}
        {!signup && !selectedConsole ? (
          <nav className="console-options" aria-label="Sign-in consoles">
            {consoles.map((item) => {
              const Icon =
                item.role === "ADMIN"
                  ? ShieldCheck
                  : item.role === "SRE"
                    ? Activity
                    : Code2;
              return (
                <a
                  key={item.role}
                  className={`console-option console-option-${item.slug}`}
                  href={`/signin/${item.slug}`}
                  onClick={(event) => follow(event, `/signin/${item.slug}`)}
                >
                  <span className="console-icon">
                    <Icon size={22} />
                  </span>
                  <span>
                    <strong>{item.label} console</strong>
                    <small>{item.description}</small>
                  </span>
                  <ArrowRight size={18} />
                </a>
              );
            })}
          </nav>
        ) : (
          <form onSubmit={submit} aria-busy={busy}>
            <label htmlFor="auth-email">
              Email address
              <input
                id="auth-email"
                name="email"
                type="email"
                required
                maxLength={254}
                placeholder="you@example.com"
                autoComplete="username"
                autoCapitalize="none"
                spellCheck={false}
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                disabled={busy}
              />
            </label>
            <label htmlFor="auth-password">
              Password
              <span className="password-field">
                <input
                  id="auth-password"
                  aria-label="Password"
                  name="password"
                  type={showPassword ? "text" : "password"}
                  required
                  minLength={signup ? 12 : 1}
                  maxLength={72}
                  autoComplete={signup ? "new-password" : "current-password"}
                  aria-describedby={signup ? "password-help" : undefined}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  disabled={busy}
                />
                <button
                  type="button"
                  aria-label={showPassword ? "Hide password" : "Show password"}
                  aria-pressed={showPassword}
                  onClick={() => setShowPassword(!showPassword)}
                >
                  {showPassword ? <EyeOff size={18} /> : <Eye size={18} />}
                </button>
              </span>
            </label>
            {signup && (
              <>
                <p id="password-help" className="password-help">
                  Use at least 12 characters. A memorable passphrase works well.
                </p>
                <label htmlFor="auth-confirm">
                  Confirm password
                  <input
                    id="auth-confirm"
                    name="confirmPassword"
                    type={showPassword ? "text" : "password"}
                    required
                    minLength={12}
                    maxLength={72}
                    autoComplete="new-password"
                    value={confirm}
                    onChange={(e) => setConfirm(e.target.value)}
                    disabled={busy}
                  />
                </label>
              </>
            )}
            {error && (
              <div className="auth-error" role="alert">
                {error}
              </div>
            )}
            <button className="primary" type="submit" disabled={busy}>
              {busy
                ? signup
                  ? "Creating account…"
                  : "Signing in…"
                : signup
                  ? "Create account"
                  : `Sign in as ${selectedConsole.label}`}
              <ArrowRight size={17} />
            </button>
          </form>
        )}
        {(signup ||
          !selectedConsole ||
          selectedConsole.role === "DEVELOPER") && (
          <p className="auth-switch">
            {signup ? "Already have an account?" : "New to Stratum?"}{" "}
            <a
              href={signup ? "/signin" : "/signup"}
              aria-disabled={busy}
              onClick={(e) => {
                follow(e, signup ? "/signin" : "/signup");
              }}
            >
              {signup ? "Sign in" : "Create an account"}
            </a>
          </p>
        )}
        <div className="local-note">
          <LockKeyhole size={17} />
          <span>
            {signup
              ? "Your account starts with developer access. An administrator can assign the services you work on."
              : selectedConsole?.role === "ADMIN"
                ? "Admin access must be assigned to your account by an existing administrator."
                : selectedConsole?.role === "SRE"
                  ? "SRE access must be assigned by your workspace administrator."
                  : selectedConsole
                    ? "Your account gives you access to services assigned by your workspace administrator."
                    : "Your role is assigned to your account. Choosing a console does not change your permissions."}
          </span>
        </div>
      </section>
    </div>
  );
}
