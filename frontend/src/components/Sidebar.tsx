import { NavLink } from 'react-router-dom';
import {
  MessageSquare,
  CreditCard,
  Building2,
  Users,
  UserCheck,
  MessageCircle,
  LogOut,
  Briefcase,
  UserCircle,
} from 'lucide-react';
import { useAuth } from '@/contexts/AuthContext';
import { cn } from '@/lib/utils';

interface SidebarProps {
  isOpen: boolean;
  onClose: () => void;
}

const menuByRole = {
  admin: [
    { icon: Building2, label: 'Escritórios', path: '/admin/escritorios' },
    { icon: UserCheck, label: 'Donos', path: '/admin/donos' },
    { icon: Users, label: 'Admins', path: '/admin/admins' },
    { icon: UserCircle, label: 'Meu Perfil', path: '/admin/perfil' },
  ],
  dono: [
    { icon: MessageCircle, label: 'Chats', path: '/dono/chats' },
    { icon: Briefcase, label: 'Advogados', path: '/dono/advogados' },
    { icon: Users, label: 'Clientes', path: '/dono/clientes' },
    { icon: UserCircle, label: 'Meu Perfil', path: '/dono/perfil' },
  ],
  advogado: [
    { icon: MessageCircle, label: 'Chats', path: '/advogado/chats' },
    { icon: UserCircle, label: 'Meu Perfil', path: '/advogado/perfil' },
  ],
  cliente: [
    { icon: MessageSquare, label: 'Chat Jurídico', path: '/cliente/chat' },
    { icon: CreditCard, label: 'Assinatura', path: '/cliente/assinatura' },
    { icon: UserCircle, label: 'Meu Perfil', path: '/cliente/perfil' },
  ],
};

const labelByRole = {
  admin: 'Painel Admin',
  dono: 'Painel do Dono',
  advogado: 'Painel do Advogado',
  cliente: 'Portal do Cliente',
};

export const Sidebar = ({ isOpen, onClose }: SidebarProps) => {
  const { user, logout } = useAuth();
  const role = user?.role ?? 'cliente';
  const menuItems = menuByRole[role] ?? [];

  return (
    <>
      {isOpen && (
        <div
          className="fixed inset-0 bg-black/50 z-40 lg:hidden"
          onClick={onClose}
        />
      )}

      <aside
        className={cn(
          "fixed top-0 left-0 h-full w-64 bg-sidebar transform transition-transform duration-300 z-50",
          "lg:translate-x-0",
          isOpen ? "translate-x-0" : "-translate-x-full"
        )}
      >
        <div className="flex flex-col h-full">
          <div className="p-6 border-b border-sidebar-border">
            <h2 className="text-xl font-bold text-sidebar-foreground">Lexone</h2>
            <p className="text-sm text-sidebar-foreground/70 mt-1">
              {labelByRole[role]}
            </p>
          </div>

          <nav className="flex-1 p-4 space-y-2 overflow-y-auto">
            {menuItems.map((item) => {
              const Icon = item.icon;
              return (
                <NavLink
                  key={item.path}
                  to={item.path}
                  onClick={onClose}
                  className={({ isActive }) =>
                    cn(
                      "flex items-center gap-3 px-4 py-3 rounded-lg transition-all",
                      isActive
                        ? "bg-sidebar-accent text-accent"
                        : "text-sidebar-foreground hover:bg-sidebar-accent/50"
                    )
                  }
                >
                  <Icon size={20} className="flex-shrink-0" />
                  <span className="truncate">{item.label}</span>
                </NavLink>
              );
            })}
          </nav>

          <div className="p-4 border-t border-sidebar-border">
            <div className="mb-3 px-4">
              <p className="text-sm font-medium text-sidebar-foreground">{user?.nome}</p>
              <p className="text-xs text-sidebar-foreground/70">{user?.email}</p>
            </div>
            <button
              onClick={logout}
              className="w-full flex items-center gap-3 px-4 py-3 rounded-lg text-sidebar-foreground hover:bg-sidebar-accent/50 transition-all"
            >
              <LogOut size={20} />
              <span>Sair</span>
            </button>
          </div>
        </div>
      </aside>
    </>
  );
};
