"use client";

import * as React from "react";
import { Settings, FileText, LogOut } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useAuth } from "@/contexts/AuthContext";

interface MenuItem {
  label: string;
  href: string;
  icon: React.ReactNode;
}

interface ProfileDropdownProps extends React.HTMLAttributes<HTMLDivElement> {
  align?: "start" | "end";
}

export function ProfileDropdown({
  className = "",
  align = "end",
  ...props
}: ProfileDropdownProps) {
  const { user, logout } = useAuth();
  const router = useRouter();
  const [open, setOpen] = React.useState(false);
  const containerRef = React.useRef<HTMLDivElement>(null);

  React.useEffect(() => {
    if (!open) return;
    const onPointerDown = (e: PointerEvent) => {
      if (containerRef.current && !containerRef.current.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") setOpen(false);
    };
    document.addEventListener("pointerdown", onPointerDown);
    window.addEventListener("keydown", onKeyDown);
    return () => {
      document.removeEventListener("pointerdown", onPointerDown);
      window.removeEventListener("keydown", onKeyDown);
    };
  }, [open]);

  if (!user) {
    return null;
  }

  const menuItems: MenuItem[] = [
    { label: "Settings", href: "/settings", icon: <Settings className="w-4 h-4 text-white/70 group-hover:text-white" /> },
    { label: "Terms & Policies", href: "/terms", icon: <FileText className="w-4 h-4 text-white/70 group-hover:text-white" /> },
  ];

  const avatarUrl =
    user.photoURL ||
    `https://ui-avatars.com/api/?name=${encodeURIComponent(user.displayName || user.email || "User")}&background=random`;

  return (
    <div ref={containerRef} className={`relative z-50 ${className}`.trim()} {...props}>
      <button
        type="button"
        aria-expanded={open}
        aria-haspopup="menu"
        onClick={() => setOpen((prev) => !prev)}
        className="flex items-center gap-4 p-1.5 sm:p-2 pr-2 sm:pr-3 rounded-full sm:rounded-2xl bg-white/5 border border-white/10 hover:border-white/20 hover:bg-white/10 transition-all duration-200 focus:outline-none"
      >
        <div className="relative">
          <div className="w-7 h-7 sm:w-8 sm:h-8 rounded-full bg-gradient-to-br from-purple-500 via-pink-500 to-orange-400 p-0.5">
            <div className="w-full h-full rounded-full overflow-hidden bg-black">
              <img
                src={avatarUrl}
                alt={user.displayName || "Profile"}
                width={32}
                height={32}
                className="w-full h-full object-cover rounded-full"
                referrerPolicy="no-referrer"
              />
            </div>
          </div>
        </div>
        <div className="text-left hidden md:block">
          <div className="text-[11px] sm:text-xs font-medium text-white tracking-tight leading-tight max-w-[100px] truncate">
            {user.displayName || "User"}
          </div>
        </div>
      </button>

      {open && (
        <div
          role="menu"
          className={`absolute top-full mt-2 w-56 p-2 bg-[#0C0414]/95 backdrop-blur-xl border border-white/10 rounded-2xl shadow-xl shadow-black/50 z-50 animate-in fade-in-0 zoom-in-95 ${
            align === "start" ? "left-0" : "right-0"
          }`}
        >
          <div className="px-2 py-1.5 mb-2 border-b border-white/10">
            <div className="text-sm font-medium text-white tracking-tight leading-tight truncate">
              {user.displayName}
            </div>
            <div className="text-xs text-white/50 tracking-tight leading-tight truncate mt-0.5">
              {user.email}
            </div>
          </div>

          <div className="space-y-1">
            {menuItems.map((item) => (
              <Link
                key={item.label}
                role="menuitem"
                href={item.href}
                onClick={() => setOpen(false)}
                className="flex items-center p-2 hover:bg-white/10 focus:bg-white/10 focus:text-white rounded-xl transition-all duration-200 cursor-pointer group border border-transparent"
              >
                <div className="flex items-center gap-2 flex-1">
                  {item.icon}
                  <span className="text-xs font-medium text-white/80 tracking-tight leading-tight whitespace-nowrap group-hover:text-white transition-colors">
                    {item.label}
                  </span>
                </div>
              </Link>
            ))}
          </div>

          <div className="my-2 h-px bg-white/10" />

          <button
            type="button"
            role="menuitem"
            onClick={async () => {
              setOpen(false);
              try {
                await logout();
              } finally {
                router.push("/");
              }
            }}
            className="w-full flex items-center gap-2 p-2 duration-200 bg-red-500/10 rounded-xl hover:bg-red-500/20 focus:bg-red-500/20 focus:text-red-400 cursor-pointer border border-transparent hover:border-red-500/30 transition-all group"
          >
            <LogOut className="w-4 h-4 text-red-500 group-hover:text-red-400" />
            <span className="text-xs font-medium text-red-500 group-hover:text-red-400">
              Sign Out
            </span>
          </button>
        </div>
      )}
    </div>
  );
}
