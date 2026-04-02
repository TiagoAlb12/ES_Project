// Script para configurar o Realm automaticamente via API

// Validar que a variável DOMAIN existe
if (!process.env.DOMAIN) {
  console.error('❌ ERRO: Variável de ambiente DOMAIN não definida!');
  console.log('💡 Execute: export DOMAIN=seu-dominio.com');
  process.exit(1);
}

const API_BASE_URL = `https://${process.env.DOMAIN}`;

const setupRealm = async () => {
  let access_token = null;

  try {
    console.log('🚀 Starting Keycloak setup...');
    console.log(`📍 Using API_BASE_URL: ${API_BASE_URL}`);
    
    // Primeiro, obtenha o token de administração
    const tokenResponse = await fetch('http://localhost:8084/realms/master/protocol/openid-connect/token', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/x-www-form-urlencoded',
      },
      body: new URLSearchParams({
        client_id: 'admin-cli',
        username: 'admin',
        password: 'admin',
        grant_type: 'password'
      })
    });

    if (!tokenResponse.ok) {
      throw new Error(`Failed to get admin token: ${tokenResponse.status}`);
    }

    const tokenData = await tokenResponse.json();
    access_token = tokenData.access_token;
    console.log('✅ Admin token obtained');

    // Helper function para fazer requests com tratamento de erro
    const makeRequest = async (url, options = {}) => {
      const defaultOptions = {
        headers: {
          'Authorization': `Bearer ${access_token}`,
          'Content-Type': 'application/json',
          ...options.headers
        }
      };

      const response = await fetch(url, { ...defaultOptions, ...options });
      
      if (response.status === 204) {
        return { status: response.status, data: null };
      }

      if (!response.ok && response.status !== 409 && response.status !== 404) {
        throw new Error(`Request failed: ${response.status} ${response.statusText}`);
      }

      const text = await response.text();
      let data = null;
      try {
        data = text ? JSON.parse(text) : null;
      } catch {
        data = text || null;
      }

      return { status: response.status, data };
    };

    // 1. Criar ou verificar o realm
    console.log('🔄 Creating realm...');
    const realmResponse = await makeRequest('http://localhost:8084/admin/realms', {
      method: 'POST',
      body: JSON.stringify({
        realm: 'vpms',
        enabled: true,
        displayName: 'VPMS - Vehicle Parking Management System',
        loginWithEmailAllowed: true,
        duplicateEmailsAllowed: false,
        resetPasswordAllowed: true,
        editUsernameAllowed: true,
        bruteForceProtected: true,
        registrationAllowed: true,
        registrationEmailAsUsername: true,
        rememberMe: true,
        verifyEmail: false,
        loginWithEmailAllowed: true
      })
    });

    if (realmResponse.status === 201) {
      console.log('✅ Realm "vpms" created successfully');
    } else if (realmResponse.status === 409) {
      console.log('ℹ️ Realm "vpms" already exists');
    } else {
      throw new Error(`Failed to create realm: ${realmResponse.status}`);
    }

    // 2. Criar o client com HTTPS
    console.log('🔄 Creating client...');
    const clientResponse = await makeRequest('http://localhost:8084/admin/realms/vpms/clients', {
      method: 'POST',
      body: JSON.stringify({
        clientId: 'vpms-web',
        name: 'VPMS Web Application',
        protocol: 'openid-connect',
        publicClient: true,
        redirectUris: [
          `${API_BASE_URL}/signin`,
          `${API_BASE_URL}/*`,
          'http://localhost/*'
        ],
        webOrigins: [
          '+'
        ],
        standardFlowEnabled: true,
        implicitFlowEnabled: false,
        directAccessGrantsEnabled: true,
        attributes: {
          'pkce.code.challenge.method': 'S256'
        }
      })
    });

    if (clientResponse.status === 201) {
      console.log('✅ Client "vpms-web" created successfully');
    } else if (clientResponse.status === 409) {
      console.log('ℹ️ Client "vpms-web" already exists');
    } else {
      throw new Error(`Failed to create client: ${clientResponse.status}`);
    }

    // 3. Criar as roles
    console.log('🔄 Creating roles...');
    const roles = ['admin', 'security', 'registered'];
    
    for (const role of roles) {
      const roleResponse = await makeRequest('http://localhost:8084/admin/realms/vpms/roles', {
        method: 'POST',
        body: JSON.stringify({
          name: role,
          description: `${role} role for VPMS`
        })
      });

      if (roleResponse.status === 201) {
        console.log(`✅ Role "${role}" created successfully`);
      } else if (roleResponse.status === 409) {
        console.log(`ℹ️ Role "${role}" already exists`);
      } else {
        console.warn(`⚠️ Could not create role "${role}": ${roleResponse.status}`);
      }
    }

    // Adicionar 'registered' às default realm roles
    console.log('🔄 Setting "registered" as default realm role...');
    const defaultRoleResponse = await makeRequest('http://localhost:8084/admin/realms/vpms/default-roles/realm', {
      method: 'POST',
      body: JSON.stringify([{ name: 'registered' }])
    });

    if (defaultRoleResponse.status === 204) {
      console.log('✅ "registered" set as default realm role');
    } else if (defaultRoleResponse.status === 409) {
      console.log('ℹ️ "registered" is already a default realm role');
    } else {
      console.warn('⚠️ Could not set "registered" as default realm role:', defaultRoleResponse.status);
    }

    // Garantir que a role "registered" está dentro de "default-roles-vpms"
    console.log('🔄 Linking "registered" to default-roles-vpms...');

    const allRolesResp = await makeRequest('http://localhost:8084/admin/realms/vpms/roles');
    const registeredRole = allRolesResp.data?.find(r => r.name === 'registered');

    if (registeredRole) {
      const addToCompositeResponse = await makeRequest(
        'http://localhost:8084/admin/realms/vpms/roles/default-roles-vpms/composites',
        {
          method: 'POST',
          body: JSON.stringify([
            {
              id: registeredRole.id,
              name: registeredRole.name
            }
          ])
        }
      );
    
      if (addToCompositeResponse.status === 204) {
        console.log('✅ "registered" added to default-roles-vpms composite');
      } else if (addToCompositeResponse.status === 409) {
        console.log('ℹ️ "registered" already in default-roles-vpms composite');
      } else {
        console.warn('⚠️ Could not add "registered" to default-roles-vpms:', addToCompositeResponse.status);
      }
    } else {
      console.error('❌ Could not find "registered" role to link to default-roles-vpms');
    }

    // 4. Configurar a role "registered" como padrão
    console.log('🔄 Configuring default role...');
    const getRolesResponse = await makeRequest('http://localhost:8084/admin/realms/vpms/roles');
    
    if (getRolesResponse.status === 200) {
      const rolesList = getRolesResponse.data;
      const registeredRole = rolesList.find(r => r.name === 'registered');
      
      if (registeredRole) {
        const defaultRolesResponse = await makeRequest('http://localhost:8084/admin/realms/vpms/default-default-roles', {
          method: 'GET'
        });

        if (defaultRolesResponse.status === 200) {
          const currentDefaultRoles = defaultRolesResponse.data;
          const isAlreadyDefault = currentDefaultRoles.some(role => role.name === 'registered');
          
          if (!isAlreadyDefault) {
            const addDefaultRoleResponse = await makeRequest(`http://localhost:8084/admin/realms/vpms/roles/${registeredRole.id}`, {
              method: 'PUT',
              body: JSON.stringify({
                ...registeredRole,
                attributes: {
                  ...registeredRole.attributes,
                  defaultRole: ['true']
                }
              })
            });

            if (addDefaultRoleResponse.status === 204) {
              console.log('✅ Role "registered" set as default successfully');
            } else {
              console.warn('⚠️ Could not set role as default via attributes, trying alternative method...');
              
              const alternativeResponse = await makeRequest('http://localhost:8084/admin/realms/vpms', {
                method: 'PUT',
                body: JSON.stringify({
                  defaultRoles: ['offline_access', 'uma_authorization', 'registered']
                })
              });

              if (alternativeResponse.status === 204) {
                console.log('✅ Role "registered" set as default via realm update');
              } else {
                console.warn('⚠️ Could not set default role via alternative method');
              }
            }
          } else {
            console.log('ℹ️ Role "registered" is already a default role');
          }
        }
      } else {
        console.warn('⚠️ Could not find "registered" role to set as default');
      }
    }

    // 5. Criar um grupo para usuários registrados e atribuir a role
    console.log('🔄 Creating user group...');
    const groupResponse = await makeRequest('http://localhost:8084/admin/realms/vpms/groups', {
      method: 'POST',
      body: JSON.stringify({
        name: 'registered-users',
        attributes: {
          description: ['Users with registered role']
        }
      })
    });

    if (groupResponse.status === 201 || groupResponse.status === 409) {
      if (groupResponse.status === 201)
        console.log('✅ Group "registered-users" created');
      else
        console.log('ℹ️ Group "registered-users" already exists');

      const groupsResponse = await makeRequest('http://localhost:8084/admin/realms/vpms/groups');
      if (groupsResponse.status === 200) {
        const groups = groupsResponse.data;
        const registeredGroup = groups.find(g => g.name === 'registered-users');

        if (registeredGroup) {
          const rolesResponse = await makeRequest('http://localhost:8084/admin/realms/vpms/roles');
          const registeredRole = rolesResponse.data.find(r => r.name === 'registered');

          if (registeredRole) {
            const groupRoleMappingResponse = await makeRequest(
              `http://localhost:8084/admin/realms/vpms/groups/${registeredGroup.id}/role-mappings/realm`,
              {
                method: 'POST',
                body: JSON.stringify([{
                  id: registeredRole.id,
                  name: registeredRole.name
                }])
              }
            );

            if (groupRoleMappingResponse.status === 204) {
              console.log('✅ Role "registered" assigned to group');
            }
          }

          const defaultGroupsResponse = await makeRequest('http://localhost:8084/admin/realms/vpms', {
            method: 'PUT',
            body: JSON.stringify({
              defaultGroups: [registeredGroup.id]
            })
          });

          if (defaultGroupsResponse.status === 204) {
            console.log('✅ Group set as default for new users');
          }
        }
      }
    }

    // 6. Configuração final do realm
    console.log('🔄 Final realm configuration...');
    const finalConfigResponse = await makeRequest('http://localhost:8084/admin/realms/vpms', {
      method: 'PUT',
      body: JSON.stringify({
        registrationAllowed: true,
        registrationEmailAsUsername: true,
        editUsernameAllowed: false,
        resetPasswordAllowed: true,
        rememberMe: true,
        verifyEmail: false,
        loginWithEmailAllowed: true,
        bruteForceProtected: true
      })
    });

    if (finalConfigResponse.status === 204) {
      console.log('✅ Final realm configuration applied');
    }

    console.log('🎉 Keycloak setup completed successfully!');
    console.log(`
    📋 SETUP SUMMARY:
    ✅ Realm: vpms
    ✅ Client: vpms-web  
    ✅ Roles: admin, security, registered
    ✅ Default Role: registered (for new users)
    ✅ User Registration: Enabled
    ✅ Default Group: registered-users
    
    🔗 Access URLs:
    Frontend: ${API_BASE_URL}
    Keycloak Admin: http://localhost:8084
      - Username: admin
      - Password: admin

    👤 Test User Registration:
    1. Go to ${API_BASE_URL}/signin
    2. Click "Create now"
    3. Register a new user
    4. The user should automatically get the "registered" role
    `);

  } catch (error) {
    console.error('❌ Setup failed:', error);
    console.log(`
    🆘 TROUBLESHOOTING:
    
    If automatic setup failed, please configure manually:
    
    1. Access: http://localhost:8084
    2. Login with: admin / admin
    3. Create Realm 'vpms' (if not exists)
    4. Create Client 'vpms-web':
       - Client ID: vpms-web
       - Access Type: public
       - Valid Redirect URIs: ${API_BASE_URL}/*, http://localhost/*
       - Web Origins: *
    5. Create Roles: admin, security, registered
    6. Set Default Role:
       - Go to Realm Settings → Roles
       - Click "Default Roles" 
       - Add 'registered' to the default roles
    7. Enable User Registration:
       - Realm Settings → Login
       - User registration: ON
    8. Create Group (optional):
       - Create group 'registered-users'
       - Assign 'registered' role to this group
       - Set as default group for new users
    `);
  }
};

// Função para verificar se o Keycloak está pronto
const waitForKeycloak = async (maxAttempts = 30) => {
  for (let attempt = 1; attempt <= maxAttempts; attempt++) {
    try {
      console.log(`🔍 Checking Keycloak (attempt ${attempt}/${maxAttempts})...`);
      const response = await fetch('http://localhost:8084/realms/master/.well-known/openid-configuration');
      if (response.ok) {
        console.log('✅ Keycloak is ready!');
        return true;
      }
    } catch (error) {
      if (attempt < maxAttempts) {
        console.log(`⏳ Keycloak not ready yet... (${error.message})`);
      } else {
        console.error(`❌ Keycloak did not become ready: ${error.message}`);
      }
    }
    
    if (attempt < maxAttempts) {
      await new Promise(resolve => setTimeout(resolve, 5000));
    }
  }
  
  throw new Error('Keycloak did not become ready in time');
};

// Executar setup quando o Keycloak estiver pronto
const initializeSetup = async () => {
  try {
    console.log('🚀 Starting Keycloak auto-setup...');
    console.log('⏳ Waiting for Keycloak to be ready...');
    
    await waitForKeycloak();
    await setupRealm();
    
  } catch (error) {
    console.error('❌ Initialization failed:', error);
    process.exit(1);
  }
};

// Iniciar o processo se executado diretamente
const currentFile = new URL(import.meta.url).pathname;
const executedFile = process.argv[1] ? new URL(`file://${process.argv[1]}`).pathname : null;

if (currentFile === executedFile) {
  initializeSetup();
} else {
  console.log('ℹ️ Script imported as a module (not executed directly)');
}

export { initializeSetup };
