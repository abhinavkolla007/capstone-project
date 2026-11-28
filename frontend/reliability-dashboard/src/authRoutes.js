export const consoles = [
  {
    role: "ADMIN",
    slug: "admin",
    label: "Admin",
    description: "Manage your workspace, people, and service policies.",
    title: "Your workspace.\nUnder control.",
  },
  {
    role: "SRE",
    slug: "sre",
    label: "SRE",
    description: "Protect uptime, manage SLOs, and investigate incidents.",
    title: "Stay ahead.\nKeep services reliable.",
  },
  {
    role: "DEVELOPER",
    slug: "developer",
    label: "Developer",
    description: "Explore your assigned services, metrics, and error budgets.",
    title: "Your services.\nA clearer picture.",
  },
];

export function authRoute(pathname) {
  const path = pathname.replace(/\/$/, "");
  return {
    signup: path === "/signup",
    console: consoles.find((item) => path === `/signin/${item.slug}`) || null,
  };
}

export function isAuthPath(pathname) {
  return /^\/(signin(?:\/[^/]+)?|signup)\/?$/.test(pathname);
}
